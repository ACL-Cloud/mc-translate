//! Client packets handed to plugins that work on connections, as id and content in one buffer.
use crate::{
    api::pumpkin::plugin::{
        event::{Event, EventPriority, EventType, JavaConnectionState, RawPacket},
        player::{JavaMinecraftVersion, JavaPlayer, Player},
    },
    link::V,
    ops::uuid,
    state,
};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};

pub const RECEIVED: u32 = 200;
const SENT: u32 = 201;
const EARLY_RECEIVED: u32 = 202;
const EARLY_SENT: u32 = 203;
/// Programs translated before `pkt.all` take them one by one.
const SENT_ALONE: u32 = 204;

/// `several`: the program takes several outgoing packets at once.
pub fn enable(several: bool) {
    static ON: AtomicBool = AtomicBool::new(false);
    if ON.swap(true, Ordering::Relaxed) { return; }
    let Some(c) = state().context.get() else { return };
    for (id, kind) in [(RECEIVED, EventType::PacketReceived), if several { (SENT, EventType::PacketsSent) } else { (SENT_ALONE, EventType::PacketSent) }, (EARLY_RECEIVED, EventType::JavaConnectionPacketReceived), (EARLY_SENT, EventType::JavaConnectionPacketSent)] {
        c.register_event(id, kind, EventPriority::Normal, true);
    }
}

/// Versions of clients, with their number in the handshake.
const VERSIONS: &[(i64, JavaMinecraftVersion)] = { use JavaMinecraftVersion::*; &[(4, V172), (5, V176), (47, V18), (107, V19), (108, V191), (109, V192), (110, V193), (210, V110), (315, V111), (316, V1111), (335, V112), (338, V1121), (340, V1122), (393, V113), (401, V1131), (404, V1132), (477, V114), (480, V1141), (485, V1142), (490, V1143), (498, V1144), (573, V115), (575, V1151), (578, V1152), (735, V116), (736, V1161), (751, V1162), (753, V1163), (754, V1164), (755, V117), (756, V1171), (757, V118), (758, V1182), (759, V119), (760, V1191), (761, V1193), (762, V1194), (763, V120), (764, V1202), (765, V1203), (766, V1205), (767, V121), (768, V1212), (769, V1214), (770, V1215), (771, V1216), (772, V1217), (773, V1219), (774, V12111), (775, V261), (776, V262), (777, V263), (778, V264)] };

/// The versions a plugin translates.
pub fn versions(numbers: &[V]) {
    let list: Vec<_> = VERSIONS.iter().filter(|(n, _)| numbers.iter().any(|x| x.int() == *n)).map(|(_, v)| *v).collect();
    if let Some(c) = state().context.get() { c.register_java_versions(&list); }
}
fn number(v: JavaMinecraftVersion) -> V { VERSIONS.iter().find(|(_, x)| *x == v).map_or(-1, |(n, _)| *n).into() }

fn join(id: i32, payload: &[u8]) -> V {
    let mut o = Vec::with_capacity(payload.len() + 3);
    let mut n = id as u32;
    while n > 127 { o.push(n as u8 | 128); n >>= 7; }
    o.push(n as u8);
    o.extend(payload);
    V::Bytes(o)
}
pub fn split(b: &[u8]) -> Option<(i32, &[u8])> {
    let mut id = 0u32;
    for (i, x) in b.iter().take(5).enumerate() {
        id |= u32::from(x & 127) << (7 * i);
        if x & 128 == 0 { return Some((id as i32, &b[i + 1..])); }
    }
    None
}

pub fn java(p: &Player) -> Option<JavaPlayer> { p.as_java() }

/// A player in game does not wait long for plugins. While a connection starts they may still load what they need.
fn look(op: &str, args: &[V]) -> Option<V> {
    if !state().enabled.load(Ordering::Acquire) { return None; }
    let limit = if matches!(args[1], V::Null) { 15 } else { 4 };
    crate::link()?.call(op, args, std::time::Duration::from_secs(limit))
}

/// Applies the answer of the plugins: keep, drop, or other packets.
fn apply(r: Option<V>, id: &mut i32, payload: &mut Vec<u8>, extra: Option<&mut Vec<RawPacket>>, answers: &mut Vec<RawPacket>, cancelled: &mut bool) {
    match r {
        None | Some(V::Bool(_)) => {}
        Some(V::List(l)) => {
            let raw = |(packet_id, b): (i32, &[u8])| RawPacket { packet_id, payload: b.to_vec() };
            answers.extend(l.iter().filter_map(|b| if let V::List(x) = b { split(x.first()?.bytes()).map(raw) } else { None }));
            let mut l = l.iter().filter(|b| !matches!(b, V::List(_))).filter_map(|b| split(b.bytes()));
            match l.next() { Some((i, b)) => { *id = i; *payload = b.to_vec(); } None => *cancelled = true }
            if let Some(extra) = extra { extra.extend(l.map(raw)); }
            // The other packets of a client before play come after the first.
            else { let mut l: Vec<_> = l.map(raw).collect(); l.append(answers); *answers = l; }
        }
        Some(_) => *cancelled = true,
    }
}

fn phase(s: JavaConnectionState) -> V {
    match s { JavaConnectionState::Handshake => "handshake", JavaConnectionState::Status => "status", JavaConnectionState::Login => "login", JavaConnectionState::Config => "config", JavaConnectionState::Play => "play" }.into()
}

/// Packets shown to plugins since the last look: number, time in total, longest.
pub struct Stats(AtomicU64, AtomicU64, AtomicU64);
pub static STATS: Stats = Stats(AtomicU64::new(0), AtomicU64::new(0), AtomicU64::new(0));
impl Stats {
    fn add(&self, ns: u64) {
        self.0.fetch_add(1, Ordering::Relaxed);
        self.1.fetch_add(ns, Ordering::Relaxed);
        self.2.fetch_max(ns, Ordering::Relaxed);
    }
    pub fn take(&self) -> (u64, u64, u64) { (self.0.swap(0, Ordering::Relaxed), self.1.swap(0, Ordering::Relaxed), self.2.swap(0, Ordering::Relaxed)) }
}

pub fn handle(event_id: u32, e: &Event) -> Result<bool, ()> {
    if !(RECEIVED..=SENT_ALONE).contains(&event_id) { return Ok(false); }
    let t = std::time::Instant::now();
    let r = show(event_id, e);
    STATS.add(t.elapsed().as_nanos() as u64);
    r
}

fn show(event_id: u32, e: &Event) -> Result<bool, ()> {
    match event_id {
        RECEIVED => {
            let mut d = e.get_packet_received()?;
            let Some(j) = java(&d.player) else { return Ok(true) };
            let r = look("pkt.in", &[(j.get_connection_id() as i64).into(), uuid(d.player.get_id()).into(), join(d.packet_id, &d.raw_payload), d.player.get_name().into()]);
            apply(r, &mut d.packet_id, &mut d.raw_payload, None, &mut Vec::new(), &mut d.cancelled);
            e.set_packet_received(d)?;
        }
        SENT => {
            let mut d = e.get_packets_sent()?;
            let Some(j) = java(&d.player) else { return Ok(true) };
            let packets: Vec<V> = d.packets.iter().map(|p| join(p.packet_id, &p.payload)).collect();
            STATS.0.fetch_add(packets.len().saturating_sub(1) as u64, Ordering::Relaxed);
            let connection = j.get_connection_id() as i64;
            let args = [connection.into(), uuid(d.player.get_id()).into(), V::List(packets), d.player.get_name().into()];
            open(connection, j);
            let r = crate::link().filter(|_| state().enabled.load(Ordering::Acquire)).and_then(|l| l.call_about("pkt.all", &args, std::time::Duration::from_secs(4), Some(connection)));
            let (before, after) = held(connection);
            let Some(V::List(mut answers)) = r else {
                for b in before.iter().chain(&after) { send("c.first", &[connection.into(), V::Bytes(b.clone())]); }
                return Ok(true);
            };
            // What plugins sent between two looks goes before the packets of this one, or after when they had answered.
            let list = |i: usize, a: &mut V| match std::mem::replace(a, V::Null) {
                V::List(l) => l,
                V::Bool(_) => d.packets.get(i).map(|p| join(p.packet_id, &p.payload)).into_iter().collect(),
                _ => Vec::new(),
            };
            if let Some(first) = answers.first_mut().filter(|_| !before.is_empty()) {
                let kept = list(0, first);
                *first = V::List(before.into_iter().map(V::Bytes).chain(kept).collect());
            }
            let end = answers.len().saturating_sub(1);
            if let Some(last) = answers.last_mut().filter(|_| !after.is_empty()) {
                let kept = list(end, last);
                *last = V::List(kept.into_iter().chain(after.into_iter().map(V::Bytes)).collect());
            }
            d.replaced = answers.iter().map(|a| match a {
                V::Bool(_) => -1,
                V::List(l) => {
                    let before = d.replacements.len();
                    d.replacements.extend(l.iter().filter_map(|b| split(b.bytes())).map(|(packet_id, b)| RawPacket { packet_id, payload: b.to_vec() }));
                    (d.replacements.len() - before) as i32
                }
                _ => 0,
            }).collect();
            e.set_packets_sent(d)?;
        }
        SENT_ALONE => {
            let mut d = e.get_packet_sent()?;
            let Some(j) = java(&d.player) else { return Ok(true) };
            let r = look("pkt.out", &[(j.get_connection_id() as i64).into(), uuid(d.player.get_id()).into(), join(d.packet_id, &d.raw_payload), d.player.get_name().into()]);
            let kept = matches!(r, None | Some(V::Bool(_)));
            apply(r, &mut d.packet_id, &mut d.raw_payload, Some(&mut d.extra_packets), &mut Vec::new(), &mut d.cancelled);
            // To clients of its own version the server sends its packet or nothing: a changed one goes as an extra.
            if !kept && !d.cancelled && j.get_version() == VERSIONS[VERSIONS.len() - 1].1 {
                d.extra_packets.insert(0, RawPacket { packet_id: d.packet_id, payload: d.raw_payload.clone() });
                d.cancelled = true;
            }
            e.set_packet_sent(d)?;
        }
        EARLY_RECEIVED => {
            let mut d = e.get_java_connection_packet_received()?;
            let r = look("pkt.in", &[(d.connection_id as i64).into(), V::Null, join(d.packet_id, &d.raw_payload), phase(d.state), number(d.version)]);
            apply(r, &mut d.packet_id, &mut d.raw_payload, None, &mut d.answers, &mut d.cancelled);
            e.set_java_connection_packet_received(&d)?;
        }
        EARLY_SENT => {
            let mut d = e.get_java_connection_packet_sent()?;
            let r = look("pkt.out", &[(d.connection_id as i64).into(), V::Null, join(d.packet_id, &d.raw_payload), phase(d.state), number(d.version)]);
            apply(r, &mut d.packet_id, &mut d.raw_payload, Some(&mut d.extra_packets), &mut d.answers, &mut d.cancelled);
            e.set_java_connection_packet_sent(&d)?;
        }
        _ => return Ok(false),
    }
    Ok(true)
}

/// A client whose packets plugins look at.
struct Line {
    to: JavaPlayer,
    /// Plugins are looking and have not answered: what they send now was sent before they saw these packets.
    looking: bool,
    held: Vec<Vec<u8>>,
    /// How many of `held` came before the answer; the others follow the packets of that answer.
    before: Option<usize>,
}
static LINES: std::sync::Mutex<std::collections::BTreeMap<i64, Line>> = std::sync::Mutex::new(std::collections::BTreeMap::new());

fn open(connection: i64, to: JavaPlayer) {
    LINES.lock().unwrap().entry(connection).or_insert(Line { to, looking: false, held: Vec::new(), before: None }).looking = true;
}
pub fn answered(connection: i64) {
    if let Some(l) = LINES.lock().unwrap().get_mut(&connection) { l.before = Some(l.held.len()); }
}
/// What plugins sent until now, before and after their answer.
fn held(connection: i64) -> (Vec<Vec<u8>>, Vec<Vec<u8>>) {
    LINES.lock().unwrap().get_mut(&connection).map(|l| {
        l.looking = false;
        let mut before = std::mem::take(&mut l.held);
        let after = before.split_off(l.before.take().unwrap_or(before.len()).min(before.len()));
        (before, after)
    }).unwrap_or_default()
}
pub fn left(connection: i64) { LINES.lock().unwrap().remove(&connection); }

/// A packet from a plugin to a client. `c.first`: made while it handled packets of this client, so it takes its place among the ones
/// plugins saw; `c.send`: goes after what the server has sent; `c.mark`: a number to be shown to plugins at that place, which never
/// leaves the server. False: not a client plugins were asked about.
pub fn send(op: &str, args: &[V]) -> bool {
    if op == "c.mark" {
        if let (Some(line), Some(n)) = (LINES.lock().unwrap().get(&args[0].int()), args.get(1)) { line.to.send_custom_payload("pb:late", &(n.int() as i32).to_be_bytes()); }
        return true;
    }
    let (first, [connection, bytes, ..]) = (match op { "c.first" => true, "c.send" => false, _ => return false }, args) else { return false };
    let mut lines = LINES.lock().unwrap();
    let Some(line) = lines.get_mut(&connection.int()) else { return false };
    if first && line.looking { line.held.push(bytes.bytes().to_vec()); return true; }
    if let Some((id, payload)) = split(bytes.bytes()) {
        if first { line.to.send_raw_packet_first(id, payload); } else { line.to.send_raw_packet(id, payload); }
    }
    true
}

/// The player of a connection.
pub fn owner(connection: i64) -> Option<JavaPlayer> {
    state().server.get()?.get_all_players().iter().filter_map(java).find(|j| j.get_connection_id() as i64 == connection)
}
