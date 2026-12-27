//! What a player sees besides the world and the chat, one line each: titles, bars, side board, player list, windows, names, sounds.
use azalea::{
    FormattedText,
    entity::EntityDataValue,
    inventory::{ItemStack, components},
    registry::item::ItemComponentsExt,
    protocol::packets::game::{ClientboundGamePacket as P, c_boss_event::Operation, c_set_objective, c_set_player_team},
};
use std::{collections::HashMap, sync::Mutex};

static KINDS: Mutex<Option<HashMap<i32, String>>> = Mutex::new(None);
/// Players of the list by id, with the text shown for them.
static LISTED: Mutex<Vec<(uuid::Uuid, String, String)>> = Mutex::new(vec![]);

/// Text with its colours, the escape character written as ^.
pub fn text(t: &FormattedText) -> String { t.to_ansi().replace('\x1b', "^").replace('\n', "\\n") }

/// Name and lore of an item.
pub fn label(s: &ItemStack) -> String {
    let Some(d) = s.as_present() else { return String::new() };
    let mut out = String::new();
    if let Some(n) = d.get_component::<components::CustomName>() { out += &format!(" '{}'", text(&n.name)); }
    else if let Some(n) = d.get_component::<components::ItemName>() { let n = text(&n.name); if !n.is_empty() { out += &format!(" ({n})"); } }
    if let Some(l) = d.get_component::<components::Lore>() && !l.lines.is_empty() { out += &format!(" {:?}", l.lines.iter().map(text).collect::<Vec<_>>()); }
    out
}

/// With ROBOT_ALL, also what is rarely looked at, as it comes.
fn raw(p: &P, kinds: &HashMap<i32, String>) {
    match p {
        P::PlayerAbilities(_) | P::GameEvent(_) | P::LevelEvent(_) | P::StopSound(_) | P::BlockUpdate(_) | P::BlockEntityData(_) | P::BlockDestruction(_) | P::HurtAnimation(_) | P::SetHealth(_)
        | P::Cooldown(_) | P::InitializeBorder(_) | P::OpenBook(_) | P::MerchantOffers(_) | P::ResourcePackPush(_) | P::ResourcePackPop(_) | P::SetDefaultSpawnPosition(_) | P::CustomChatCompletions(_)
        | P::ClearTitles(_) | P::SetTitlesAnimation(_) | P::SetEquipment(_) | P::MapItemData(_) | P::SetExperience(_) => println!("RAW {}", format!("{p:?}").chars().take(500).collect::<String>()),
        P::AddEntity(a) if a.data != 0 => println!("RAW AddEntity {:?} data={}", a.entity_type, a.data),
        P::SetEntityData(d) => for i in &d.packed_items.0 { println!("RAW DATA {} {} {:?}", kinds.get(&d.id.0).map_or("?", String::as_str), i.index, i.value); },
        _ => {}
    }
}

/// The colors of the maps the server sent, for the action `map`.
pub static MAPS: std::sync::Mutex<std::collections::BTreeMap<u32, Vec<u8>>> = std::sync::Mutex::new(std::collections::BTreeMap::new());

pub fn show(p: &P) {
    let mut kinds = KINDS.lock().unwrap();
    let kinds = kinds.get_or_insert_default();
    if std::env::var_os("ROBOT_ALL").is_some() { raw(p, kinds); }
    match p {
        P::SetTitleText(t) => println!("TITLE {}", text(&t.text)),
        P::SetSubtitleText(t) => println!("SUBTITLE {}", text(&t.text)),
        P::SetActionBarText(t) => println!("ACTIONBAR {}", text(&t.text)),
        P::BossEvent(b) => match &b.operation {
            Operation::Add(a) => println!("BOSSBAR add {} {:.2} {:?}", text(&a.name), a.progress, a.style),
            Operation::Remove => println!("BOSSBAR remove"),
            Operation::UpdateProgress(x) => println!("BOSSBAR progress {x:.2}"),
            Operation::UpdateName(n) => println!("BOSSBAR name {}", text(n)),
            Operation::UpdateStyle(s) => println!("BOSSBAR style {s:?}"),
            Operation::UpdateProperties(_) => {}
        },
        P::SetObjective(o) => match &o.method {
            c_set_objective::Method::Add { display_name, .. } | c_set_objective::Method::Change { display_name, .. } => println!("BOARD {}", text(display_name)),
            c_set_objective::Method::Remove => println!("BOARD removed"),
        },
        P::SetDisplayObjective(o) => println!("BOARD at {:?}", o.slot),
        P::SetScore(s) => println!("SCORE {} {} {}", s.display.as_ref().map_or_else(|| s.owner.clone(), text), s.score, s.number_format.as_ref().map(|f| format!("{f:?}")).unwrap_or_default()),
        P::TabList(t) => println!("TABLIST {} | {}", text(&t.header), text(&t.footer)),
        P::PlayerInfoUpdate(i) => for e in &i.entries {
            // The picture of the skin, without what changes at each request.
            if i.actions.add_player && let Some(url) = e.profile.properties.map.get("textures").and_then(|t| skin(&t.value)) { println!("SKIN {} {url}", e.profile.name); }
            let mut listed = LISTED.lock().unwrap();
            if i.actions.add_player && !listed.iter().any(|l| l.0 == e.profile.uuid) {
                println!("IN LIST {}", e.profile.name);
                listed.push((e.profile.uuid, e.profile.name.clone(), String::new()));
            }
            if i.actions.update_display_name && let Some(l) = listed.iter_mut().find(|l| l.0 == e.profile.uuid) {
                let shown = e.display_name.as_ref().map(|t| text(t)).unwrap_or_default();
                if shown != l.2 { println!("LISTED {} {shown}", l.1); l.2 = shown; }
            }
        },
        P::PlayerInfoRemove(r) => {
            let mut listed = LISTED.lock().unwrap();
            for id in &r.profile_ids { if let Some(i) = listed.iter().position(|l| l.0 == *id) { println!("OUT OF LIST {}", listed.remove(i).1); } }
        }
        P::SetPlayerTeam(t) => match &t.method {
            c_set_player_team::Method::Add((q, m)) => println!("TEAM prefix='{}' suffix='{}' {m:?}", text(&q.player_prefix), text(&q.player_suffix)),
            c_set_player_team::Method::Change(q) => println!("TEAM prefix='{}' suffix='{}'", text(&q.player_prefix), text(&q.player_suffix)),
            c_set_player_team::Method::Join(m) => println!("TEAM join {m:?}"),
            _ => {}
        },
        P::OpenScreen(o) => println!("OPEN {:?} {}", o.menu_type, text(&o.title)),
        P::OpenSignEditor(_) => println!("SIGN EDITOR"),
        P::AddEntity(a) => { kinds.insert(a.id.0, format!("{:?}", a.entity_type)); }
        P::SetEntityData(d) => {
            let kind = kinds.get(&d.id.0).cloned().unwrap_or_default();
            for i in &d.packed_items.0 {
                match &i.value {
                    EntityDataValue::FormattedText(t) => println!("LABEL {kind} {}", text(t)),
                    EntityDataValue::OptionalFormattedText(Some(t)) => println!("LABEL {kind} {}", text(t)),
                    EntityDataValue::ItemStack(s) if s.is_present() => println!("HOLDS {kind} {:?}x{}{}", s.kind(), s.count(), label(s)),
                    _ => {}
                }
            }
        }
        P::SetPassengers(s) => println!("RIDE {} {}", kinds.get(&s.vehicle.0).map_or("unknown", String::as_str), s.passengers.len()),
        P::Login(l) => { kinds.insert(l.entity_id.0, "Self".into()); }
        P::UpdateMobEffect(m) if kinds.get(&m.entity_id.0).is_some_and(|k| k == "Self") => println!("EFFECT {:?} {:?}", m.mob_effect, m.data.amplifier),
        P::Sound(s) => println!("SOUND {:?}", s.sound),
        P::CustomPayload(c) if c.identifier.to_string().starts_with("tab:") => println!("MOD {} {}", c.identifier, c.data.iter().map(|b| if (32..127).contains(b) { (*b as char).to_string() } else { format!("\\{b}") }).collect::<String>()),
        P::CustomPayload(c) if c.identifier.to_string().starts_with("voicechat:") => {
            println!("MOD {} {}", c.identifier, c.data.len());
            if c.identifier.to_string() == "voicechat:secret" { println!("SECRET {}", c.data.iter().map(|b| format!("{b:02x}")).collect::<String>()) }
        }
        P::CustomPayload(c) => println!("PAYLOAD {} {}", c.identifier, c.data.len()),
        P::MapItemData(m) => if let Some(a) = &m.color_patch.0 {
            let mut maps = MAPS.lock().unwrap();
            let map = maps.entry(m.map_id).or_insert_with(|| vec![0; 128 * 128]);
            let w = a.width.get() as usize;
            for (i, c) in a.map_colors.iter().enumerate() {
                let at = (a.start_y as usize + i / w) * 128 + a.start_x as usize + i % w;
                if let Some(x) = map.get_mut(at) { *x = *c; }
            }
        },
        P::Transfer(t) => println!("TRANSFER {t:?}"),
        _ => {}
    }
}

/// End of the picture's address in a skin property.
fn skin(value: &str) -> Option<String> {
    let (mut bits, mut n, mut out) = (0u32, 0, vec![]);
    for c in value.bytes().filter(|c| *c != b'=') {
        let v = match c { b'A'..=b'Z' => c - b'A', b'a'..=b'z' => c - b'a' + 26, b'0'..=b'9' => c - b'0' + 52, b'+' => 62, b'/' => 63, _ => return None };
        bits = bits << 6 | v as u32; n += 6;
        if n >= 8 { n -= 8; out.push((bits >> n) as u8); }
    }
    let t = String::from_utf8_lossy(&out).into_owned();
    let u = t.split("/texture/").nth(1)?.split('"').next()?;
    Some(u.chars().take(16).collect())
}
