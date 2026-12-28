//! QA client. MODE=load: N bots walk, dig and place. MODE=ctl: one bot driven by stdin lines.
use std::{
    env,
    sync::{
        Arc,
        atomic::{AtomicU64, Ordering::Relaxed},
    },
    time::Duration,
};

use azalea::{BlockPos, WalkDirection, pathfinder::goals::BlockPosGoal, prelude::*, swarm::prelude::*};
use parking_lot::Mutex;

mod ui;

static JOINED: AtomicU64 = AtomicU64::new(0);
static DISC: AtomicU64 = AtomicU64::new(0);
static MINED: AtomicU64 = AtomicU64::new(0);
static PLACED: AtomicU64 = AtomicU64::new(0);
static CHUNKS: AtomicU64 = AtomicU64::new(0);
static PACKETS: AtomicU64 = AtomicU64::new(0);
static DEATHS: AtomicU64 = AtomicU64::new(0);

#[derive(Default)]
struct Inner {
    t: u64,
    rng: u64,
    mining: Option<BlockPos>,
    place: Option<BlockPos>,
}
#[derive(Clone, Component, Default)]
struct State(Arc<Mutex<Inner>>);
#[derive(Clone, Default, Resource)]
struct SwarmState;

fn e(k: &str, d: &str) -> String {
    env::var(k).unwrap_or(d.into())
}

#[tokio::main]
async fn main() -> AppExit {
    let n: usize = e("BOTS", "1").parse().unwrap();
    let mut b = SwarmBuilder::new()
        .set_handler(handle)
        .set_swarm_handler(swarm_handle)
        .join_delay(Duration::from_millis(e("JOIN_MS", "300").parse().unwrap()));
    for i in 0..n {
        b = b.add_account_with_state(
            Account::offline(&format!("{}{i}", e("NAME", "qabot"))),
            State::default(),
        );
    }
    tokio::spawn(async {
        loop {
            tokio::time::sleep(Duration::from_secs(10)).await;
            println!(
                "STAT joined={} disc={} mined={} placed={} chunks={} packets={} deaths={}",
                JOINED.load(Relaxed), DISC.load(Relaxed), MINED.load(Relaxed), PLACED.load(Relaxed),
                CHUNKS.load(Relaxed), PACKETS.load(Relaxed), DEATHS.load(Relaxed)
            );
        }
    });
    b.set_swarm_state(SwarmState).start(e("SERVER", "127.0.0.1:25565").as_str()).await
}

async fn swarm_handle(_s: Swarm, ev: SwarmEvent, _st: SwarmState) -> eyre::Result<()> {
    if let SwarmEvent::Disconnect(a, _) = &ev {
        println!("SWARM_DISCONNECT {}", a.username());
    }
    Ok(())
}

fn state_at(bot: &Client, p: BlockPos) -> String {
    match bot.world() {
        Ok(w) => match w.read().get_block_state(p) {
            Some(s) => format!("{s:?}"),
            None => "UNLOADED".into(),
        },
        Err(_) => "NOWORLD".into(),
    }
}
fn is_air(bot: &Client, p: BlockPos) -> bool {
    bot.world().ok().and_then(|w| w.read().get_block_state(p)).map(|s| s.is_air()).unwrap_or(false)
}

async fn handle(bot: Client, event: Event, state: State) -> eyre::Result<()> {
    match event {
        Event::Init => {
            if let Ok(l) = env::var("MCLANG") {
                let _ = bot.set_client_information(azalea::ClientInformation { language: l, ..Default::default() });
            }
        }
        Event::Spawn => {
            JOINED.fetch_add(1, Relaxed);
            println!("SPAWN {} {:?}", bot.username(), bot.position());
            if e("MODE", "load") == "ctl" {
                static ONCE: std::sync::Once = std::sync::Once::new();
                ONCE.call_once(|| {
                    tokio::spawn(ctl(bot.clone()));
                });
            }
        }
        Event::Disconnect(r) => {
            DISC.fetch_add(1, Relaxed);
            println!("DISCONNECT {} {:?}", bot.username(), r.map(|r| r.to_string()));
        }
        Event::ConnectionFailed(r) => println!("CONNFAIL {r:?}"),
        Event::Death(_) => {
            DEATHS.fetch_add(1, Relaxed);
            println!("DEATH {}", bot.username());
        }
        Event::Chat(m) => {
            if e("MODE", "load") == "ctl" {
                // The client library does not know the server's own way of showing a message as it is.
                let said = match &m {
                    azalea::chat::ChatPacket::Disguised(d) if format!("{:?}", d.chat_type).contains("raw") => ui::text(&d.message),
                    // Nor a player's message shown as it is, which it leaves empty.
                    azalea::chat::ChatPacket::Player(p) if m.message().to_string().is_empty() => p.unsigned_content.as_ref().map_or_else(|| p.body.content.clone(), ui::text),
                    _ => ui::text(&m.message()),
                };
                // Above the hot bar, whichever of its two packets the server used.
                let place = if matches!(&m, azalea::chat::ChatPacket::System(s) if s.overlay) { "ACTIONBAR" } else { "CHAT" };
                println!("{place} {said}"); if std::env::var("CHATDBG").is_ok() { println!("CHATDBG {m:?}"); }
            }
        }
        Event::ReceiveChunk(_) => {
            CHUNKS.fetch_add(1, Relaxed);
        }
        Event::Packet(p) => {
            PACKETS.fetch_add(1, Relaxed);
            if e("MODE", "load") == "ctl" { ui::show(&p) }
        }
        Event::Tick => {
            if e("MODE", "load") == "load" {
                tick(&bot, &state);
            }
        }
        _ => {}
    }
    Ok(())
}

fn tick(bot: &Client, state: &State) {
    let mut s = state.0.lock();
    if s.t == 0 {
        s.rng = bot.username().bytes().fold(1469598103934665603u64, |a, b| (a ^ b as u64).wrapping_mul(1099511628211)) | 1;
        s.t = s.rng % 100;
    }
    s.t += 1;
    let Ok(pos) = bot.position() else { return };
    let feet = BlockPos::from(pos);
    // 160-tick cycle: 80 walk, dig, place
    match s.t % 160 {
        0 => {
            s.rng ^= s.rng << 13;
            s.rng ^= s.rng >> 7;
            s.rng ^= s.rng << 17;
            let yaw = (s.rng % 360) as f32 - 180.0;
            let _ = bot.set_direction(yaw, 0.0);
            bot.walk(WalkDirection::Forward);
            let _ = bot.set_jumping(true);
        }
        80 => {
            bot.walk(WalkDirection::None);
            let _ = bot.set_jumping(false);
        }
        90 => {
            let d = [(1, 0), (-1, 0), (0, 1), (0, -1)][(s.rng >> 8) as usize % 4];
            let p = BlockPos::new(feet.x + d.0, feet.y - 1, feet.z + d.1);
            if !is_air(bot, p) {
                bot.look_at(p.center());
                bot.start_mining(p);
                s.mining = Some(p);
            }
        }
        125 => {
            if let Some(p) = s.mining.take() {
                if is_air(bot, p) {
                    MINED.fetch_add(1, Relaxed);
                    // place against the block below the hole
                    let under = BlockPos::new(p.x, p.y - 1, p.z);
                    if !is_air(bot, under) {
                        bot.set_selected_hotbar_slot(0);
                        bot.look_at(under.center());
                        bot.block_interact(under);
                        s.place = Some(p);
                    }
                }
            }
        }
        150 => {
            if let Some(p) = s.place.take()
                && !is_air(bot, p)
            {
                PLACED.fetch_add(1, Relaxed);
            }
        }
        _ => {}
    }
}

fn bp(a: &[&str]) -> Option<BlockPos> {
    Some(BlockPos::new(a.first()?.parse().ok()?, a.get(1)?.parse().ok()?, a.get(2)?.parse().ok()?))
}

async fn ctl(bot: Client) {
    use tokio::io::{AsyncBufReadExt, BufReader};
    let mut l = BufReader::new(tokio::io::stdin()).lines();
    while let Ok(Some(line)) = l.next_line().await {
        let a: Vec<&str> = line.split_whitespace().collect();
        let Some(&c) = a.first() else { continue };
        println!("> {line}");
        match c {
            "say" => bot.chat(&line[4..]),
            "sleep" => tokio::time::sleep(Duration::from_secs_f32(a[1].parse().unwrap())).await,
            "pos" => println!("POS {:?} hp={:?} food={:?} world={:?}", bot.position(), bot.health().ok(), bot.hunger().ok().map(|h| h.food), bot.world_name().ok()),
            "block" => if let Some(p) = bp(&a[1..]) { println!("BLOCK {p:?} {}", state_at(&bot, p)) },
            "column" => {
                let (x, z): (i32, i32) = (a[1].parse().unwrap(), a[2].parse().unwrap());
                for y in (-64..320).rev() {
                    let p = BlockPos::new(x, y, z);
                    if !is_air(&bot, p) { println!("TOP {p:?} {}", state_at(&bot, p)); break; }
                }
            }
            "hash" => {
                // hash hash x0 y0 z0 x1 y1 z1: content digest of a box, plus unloaded count
                let (Some(p), Some(q)) = (bp(&a[1..]), bp(&a[4..])) else { continue };
                let (mut h, mut un, mut air) = (1469598103934665603u64, 0, 0);
                for x in p.x..=q.x { for z in p.z..=q.z { for y in p.y..=q.y {
                    let s = state_at(&bot, BlockPos::new(x, y, z));
                    if s == "UNLOADED" { un += 1 } else if s.contains("air") || s.contains("Air") { air += 1 }
                    for b in s.bytes() { h = (h ^ b as u64).wrapping_mul(1099511628211) }
                }}}
                println!("HASH {h:016x} unloaded={un} air={air}");
            }
            "mine" => if let Some(p) = bp(&a[1..]) {
                bot.look_at(p.center());
                let r = tokio::time::timeout(Duration::from_secs(20), bot.mine(p)).await;
                println!("MINE {} {}", if r.is_ok() { "done" } else { "timeout" }, state_at(&bot, p));
            },
            "use" => if let Some(p) = bp(&a[1..]) { bot.look_at(p.center()); bot.block_interact(p) },
            "useitem" => bot.start_use_item(),
            "slot" => bot.set_selected_hotbar_slot(a[1].parse().unwrap()),
            "goto" => if let Some(p) = bp(&a[1..]) {
                let r = tokio::time::timeout(Duration::from_secs(40), bot.goto(BlockPosGoal(p))).await;
                println!("GOTO {} {:?}", r.is_ok(), bot.position());
            },
            "walk" => {
                bot.walk(WalkDirection::Forward);
                tokio::time::sleep(Duration::from_secs_f32(a[1].parse().unwrap())).await;
                bot.walk(WalkDirection::None);
                println!("POS {:?}", bot.position());
            }
            "look" => { let _ = bot.set_direction(a[1].parse().unwrap(), a[2].parse().unwrap()); }
            "inv" => match bot.menu() {
                Ok(m) => println!("INV {:?}", m.slots().iter().enumerate().filter(|(_, s)| !s.is_empty()).map(|(i, s)| format!("{i}:{:?}x{}{}", s.kind(), s.count(), ui::label(s))).collect::<Vec<_>>()),
                Err(x) => println!("INV err {x:?}"),
            },
            "ents" => {
                use azalea::ecs::prelude::Without;
                let _ = std::marker::PhantomData::<Without<State>>;
                let me = bot.position();
                match bot.nearest_entities::<()>() {
                    Ok(v) => for x in v.iter().take(a.get(1).and_then(|n| n.parse().ok()).unwrap_or(30)) {
                        println!("ENT {:?} {:?} hp={:?}", x.kind().ok(), x.position().ok(), x.health().ok());
                    },
                    Err(x) => println!("ENT err {x:?}"),
                }
                println!("ENTS from {me:?}");
            }
            "attack" | "interact" => {
                let want = a[1].to_lowercase();
                let me = Some(bot.uuid()); // the list starts with the robot itself
                if let Ok(v) = bot.nearest_entities::<()>() {
                    if let Some(x) = v.iter().filter(|x| x.uuid().ok() != me).find(|x| x.kind().map(|k| format!("{k:?}").to_lowercase() == want).unwrap_or(false)) {
                        let _ = x.look_at();
                        if c == "attack" { x.attack() } else { x.interact() }
                        println!("{c} {:?}", x.position().ok());
                    } else { println!("{c} NONE") }
                }
            }
            "menu" => match (bot.menu(), bot.get_component::<azalea::entity::inventory::Inventory>().map(|i| i.id)) {
                (Ok(m), id) => {
                    let k = format!("{m:?}");
                    println!("MENU id={} kind={} size={} {:?}", if id == Some(0) || id.is_none() { "none" } else { "open" }, k.split(|c: char| !c.is_alphanumeric()).next().unwrap_or(""), m.slots().len(),
                        m.slots().iter().enumerate().filter(|(_, s)| !s.is_empty()).map(|(i, s)| format!("{i}:{:?}x{}{}", s.kind(), s.count(), ui::label(s))).collect::<Vec<_>>());
                }
                (Err(x), _) => println!("MENU err {x:?}"),
            },
            "click" => {
                let n: usize = a[2].parse().unwrap();
                if let Ok(h) = bot.get_container() {
                    match a[1] { "l" => h.left_click(n), "r" => h.right_click(n), _ => h.shift_click(n) }
                }
            }
            "close" => { if let Ok(h) = bot.get_container() { h.send_close(); } }
            "timemine" => if let Some(p) = bp(&a[1..]) {
                bot.look_at(p.center());
                let t = std::time::Instant::now();
                let _ = tokio::time::timeout(Duration::from_secs(20), bot.mine(p)).await;
                println!("TIMEMINE {} {:.1}s", state_at(&bot, p), (t.elapsed().as_secs_f32() * 2.0).round() / 2.0);
            },
            "lookat" => if let Some(p) = bp(&a[1..]) { bot.look_at(p.center()) },
            // map: what is drawn on the maps this player was sent (their numbers may differ).
            "map" => for m in ui::MAPS.lock().unwrap().values() {
                use std::hash::{DefaultHasher, Hash, Hasher};
                let mut h = DefaultHasher::new(); m.hash(&mut h);
                println!("MAP drawn={} colors={} {:016x}", m.iter().filter(|c| **c > 3).count(), m.iter().collect::<std::collections::HashSet<_>>().len(), h.finish());
            },
            // trade N: chooses an offer of the merchant; its price goes from the inventory to the trade.
            "trade" => bot.write_packet(azalea::protocol::packets::game::ServerboundSelectTrade { item: a[1].parse().unwrap() }),
            // send CHANNEL [HEX]: as a mod of the client would.
            "send" => {
                use azalea::protocol::packets::game::ServerboundCustomPayload;
                let bytes: Vec<u8> = a.get(2).map_or(vec![], |h| (0..h.len() / 2).map(|i| u8::from_str_radix(&h[2 * i..2 * i + 2], 16).unwrap()).collect());
                bot.write_packet(ServerboundCustomPayload { identifier: a[1].parse().unwrap(), data: bytes.into() });
            }
            "release" => {
                use azalea::protocol::packets::game::s_player_action::{Action, ServerboundPlayerAction};
                bot.write_packet(ServerboundPlayerAction { action: Action::ReleaseUseItem, pos: BlockPos::new(0, 0, 0), direction: azalea::core::direction::Direction::Down, seq: 0 });
            }
            // fly N: what a cheating client does, it says it rises by N blocks without anything to carry it.
            "fly" => {
                use azalea::protocol::{common::movements::MoveFlags, packets::game::ServerboundMovePlayerPos};
                let Ok(from) = bot.position() else { continue };
                for i in 1..=a[1].parse::<u32>().unwrap() * 2 {
                    bot.write_packet(ServerboundMovePlayerPos { pos: from.up(f64::from(i) * 0.5), flags: MoveFlags { on_ground: false, horizontal_collision: false } });
                    tokio::time::sleep(Duration::from_millis(50)).await;
                }
            }
            "jump" => bot.jump(),
            "sneak" => { let _ = bot.set_crouching(a[1] == "1"); }
            "quit" => { bot.disconnect(); tokio::time::sleep(Duration::from_secs(1)).await; std::process::exit(0) }
            _ => println!("?"),
        }
    }
    tokio::time::sleep(Duration::from_secs(1)).await;
    std::process::exit(0)
}
