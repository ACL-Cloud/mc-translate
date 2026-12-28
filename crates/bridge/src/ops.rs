//! Operations plugins ask of the server.
use crate::{
    api::pumpkin::plugin::{
        common::{BlockPos, GameMode, Hand},
        damage_types::DamageType,
        entity_types::EntityType,
        gui::Gui,
        item_stack::ItemStack,
        player::{JavaKickOptions, JavaResourcePack, PlayerWeather, PermissionLevel, Player, SocketTeardownPolicy},
        screens::Screen,
        server::{CommandSender, Server},
        sounds::SoundCategory,
        statistics::StatisticCategory,
        text::TextComponent,
        uuid::Uuid,
        world::{self, BlockFlags, World, WorldDifficulty, WorldSpawnLocation},
    },
    link::V,
    state, vals,
};
use std::sync::Arc;

include!(concat!(env!("OUT_DIR"), "/keys.rs"));
pub(crate) mod entities;
mod worlds;
pub(crate) mod generation;
pub use entities::info;
type R = Result<V, String>;

pub static FOOD_SET: std::sync::atomic::AtomicBool = std::sync::atomic::AtomicBool::new(false);
pub fn text(json: &str) -> TextComponent { TextComponent::from_json(json).unwrap_or_else(|_| TextComponent::text(json)) }

pub fn uuid(u: Uuid) -> String {
    let h = format!("{:016x}{:016x}", u.high, u.low);
    format!("{}-{}-{}-{}-{}", &h[..8], &h[8..12], &h[12..16], &h[16..20], &h[20..])
}
fn parse_uuid(s: &str) -> Option<Uuid> {
    let n = u128::from_str_radix(&s.replace('-', ""), 16).ok()?;
    Some(Uuid { high: (n >> 64) as u64, low: n as u64 })
}

fn server() -> Result<&'static Server, String> { state().server.get().ok_or_else(|| "server not ready".into()) }

pub fn player(id: &str) -> Result<Arc<Player>, String> {
    if let Some(p) = state().players.lock().unwrap().get(id) { return Ok(p.clone()); }
    let p = parse_uuid(id).and_then(|u| state().server.get()?.get_player_by_uuid(u)).ok_or("player is not online")?;
    let p = Arc::new(p);
    state().players.lock().unwrap().insert(id.into(), p.clone());
    Ok(p)
}

/// Folder of the first world.
pub fn first_world() -> &'static String {
    static NAME: std::sync::OnceLock<String> = std::sync::OnceLock::new();
    NAME.get_or_init(|| state().server.get().and_then(|s| s.get_all_worlds().first().map(World::get_name)).unwrap_or_else(|| "world".into()))
}

/// The folder name the original server gives: "world", "world_nether", "world_the_end".
pub fn world_name(w: &World) -> String {
    let (n, d) = (w.get_name(), w.get_dimension());
    // Worlds made by plugins have a folder of their own; the three first ones share theirs.
    match d.rsplit(':').next() {
        Some("the_nether") if n == *first_world() => n + "_nether",
        Some("the_end") if n == *first_world() => n + "_the_end",
        _ => n,
    }
}
/// A handle to give away.
pub fn new_world(name: &str) -> Result<World, String> {
    let find = || Ok::<_, String>(server()?.get_all_worlds().into_iter().find(|w| world_name(w).eq_ignore_ascii_case(name)));
    if let Some(w) = find()? { return Ok(w); }
    // The list of the server was seen without a world that is there, for a moment, under load.
    let seen = || Ok::<_, String>(server()?.get_all_worlds().iter().map(|w| format!("{} {}", w.get_name(), w.get_dimension())).collect::<Vec<_>>());
    let first = seen()?;
    for n in 1..=if name.starts_with(first_world().as_str()) { 40 } else { 0 } {
        std::thread::sleep(std::time::Duration::from_millis(5));
        if let Some(w) = find()? {
            eprintln!("The world {name} was missing for {} ms: {first:?}", n * 5);
            return Ok(w);
        }
    }
    Err(format!("unknown world {name}, there are {first:?}"))
}
pub fn world(name: &str) -> Result<Arc<World>, String> {
    if let Some(w) = state().worlds.lock().unwrap().get(name) { return Ok(w.clone()); }
    let w = Arc::new(new_world(name)?);
    state().worlds.lock().unwrap().insert(name.into(), w.clone());
    Ok(w)
}

pub fn place(w: &World, p: (f64, f64, f64), yaw: f32, pitch: f32) -> V { V::List(vals![world_name(w), p.0, p.1, p.2, yaw, pitch]) }
pub fn here(p: &Player) -> V { place(&p.get_world(), p.get_position(), p.get_yaw(), p.get_pitch()) }

fn full(key: &str) -> String { if key.contains(':') { key.into() } else { format!("minecraft:{key}") } }

pub fn state_string(name: &str, props: &[(String, String)]) -> String {
    let mut out = full(name);
    if !props.is_empty() {
        let l: Vec<_> = props.iter().map(|(k, v)| format!("{k}={v}")).collect();
        out += &format!("[{}]", l.join(","));
    }
    out
}

pub(crate) fn parse_state(s: &str) -> Result<u16, String> {
    let (name, props) = s.split_once('[').unwrap_or((s, ""));
    let props: Vec<(String, String)> =
        props.trim_end_matches(']').split(',').filter_map(|p| p.split_once('=')).map(|(a, b)| (a.into(), b.into())).collect();
    world::resolve_block_state(name.trim_start_matches("minecraft:"), &props).ok_or_else(|| format!("unknown block {s}"))
}

mod nbt;
mod packets;

pub fn item(s: Option<ItemStack>) -> V {
    try_item(s).unwrap_or_else(|e| {
        crate::log(2, &format!("Event item conversion failed: {e}"));
        V::Null
    })
}

fn try_item(s: Option<ItemStack>) -> R {
    let Some(s) = s else { return Ok(V::Null) };
    let n = s.get_count();
    let key = full(&s.get_registry_key());
    if n == 0 || key == "minecraft:air" { return Ok(V::Null); }
    let tree = packets::saved(&s)?;
    if nbt::components(&tree).is_empty() { return Ok(V::List(vals![key, i32::from(n)])); }
    nbt::encode(&tree).map(V::Bytes)
}

fn stack(v: &V, now: Option<ItemStack>) -> Result<Option<ItemStack>, String> {
    let next = match v {
        V::Null => return Ok(None),
        V::Bytes(bytes) => {
            let tree = nbt::decode(bytes)?;
            if let Some(old) = &now && let Some(n) = nbt::count(&tree)
                && old.get_count() != 0
                && nbt::same_saved_data(&tree, &packets::saved(&old.with_count(n))?)? {
                return Ok(Some(old.with_count(n)));
            }
            packets::restore(&tree)?
        }
        V::List(pair) if pair.len()==2 => {
            let count = pair[1].int().clamp(1,99) as u8;
            let name = pair[0].str().trim_start_matches("minecraft:");
            if let Some(old) = &now && old.get_registry_key()==name
                && old.get_count() != 0 && nbt::components(&packets::saved(old)?).is_empty() {
                return Ok(Some(old.with_count(count)));
            }
            let item = ItemStack::new(name, count);
            if item.get_registry_key() == "air" { return Err("invalid item key".into()); }
            item
        }
        _ => return Err("invalid item value".into()),
    };
    if let Some(old) = now && old.is_similar(next.clone()) {
        return Ok(Some(old.with_count(next.get_count())));
    }
    Ok(Some(next))
}

fn category(s: &str) -> SoundCategory {
    use SoundCategory::*;
    match s {
        "music" => Music, "records" => Records, "weather" => Weather, "blocks" => Blocks, "hostile" => Hostile, "neutral" => Neutral,
        "players" => Players, "ambient" => Ambient, "voice" => Voice, "ui" => Ui, _ => Master,
    }
}

/// Bukkit numbers slots hotbar, storage, boots to helmet, off hand; so does the server.
fn slot(v: &V) -> Result<u8, String> { u8::try_from(v.int()).ok().filter(|s| *s < 41).ok_or_else(|| "slot out of range".into()) }

pub fn player_info(p: &Player) -> V {
    V::List(vals![uuid(p.get_id()), p.get_name(), p.as_entity().get_id(), p.get_ip(), p.as_java().map(|j| j.get_server_address())])
}

fn category_of(name: &str) -> Result<StatisticCategory, String> {
    use StatisticCategory::*;
    Ok(match name {
        "mined" => Mined, "crafted" => Crafted, "used" => Used, "broken" => Broken, "picked-up" => PickedUp, "dropped" => Dropped, "killed" => Killed, "killed-by" => KilledBy, "custom" => Custom,
        _ => return Err(format!("no statistics named {name}")),
    })
}
/// The number of the thing counted; entity types come by name.
fn stat_id(v: &V) -> Result<i32, String> {
    if v.str().is_empty() { return Ok(v.int() as i32); }
    // The interface leaves the two last types out: players and fishing bobbers.
    match v.str() { "player" => Some(EntityType::ZombifiedPiglin as i32 + 1), x => entity_type(x).map(|e| e as i32) }.ok_or_else(|| format!("no entity type named {}", v.str()))
}

/// What the menu opened by a plugin holds now.
pub fn menu(who: &str) -> V {
    let content = state().menus.lock().unwrap().get(who).cloned();
    content.map_or(V::Null, |c| V::List((0..c.get_size()).map(|i| item(c.get_item(i))).collect()))
}

pub fn exec(op: &str, a: &[V]) -> R {
    let arg = |i: usize| a.get(i).unwrap_or(&V::Null);
    let id = arg(0).str();
    let block = || BlockPos { x: arg(1).int() as i32, y: arg(2).int() as i32, z: arg(3).int() as i32 };
    match op {
        op if op.starts_with("e.") => return entities::exec(&op[2..], a),
        "item.write" => return packets::write(stack(arg(0), None)?),
        "item.read" => return packets::read(arg(0).bytes()),
        "log" => {
            let name = arg(1).str();
            let mut m = arg(2).str().to_string();
            // Console messages are text components, logger lines are plain.
            if name.is_empty() && let Ok(t) = TextComponent::from_json(&m) { m = t.to_pretty_console(); }
            crate::log(arg(0).int(), &if name.is_empty() || name == "Minecraft" { m } else { format!("[{name}] {m}") });
        }
        "hello" => {
            let s = server()?;
            let info = vals![
                state().paper_version.as_str(), s.get_minecraft_version(), s.get_max_players(), i32::from(s.get_port()),
                i32::from(s.get_view_distance()), i32::from(s.get_simulation_distance()), s.is_online_mode()
            ];
            let mut worlds = s.get_all_worlds();
            worlds.sort_by_key(|w| !w.get_dimension().contains("overworld"));
            let worlds: Vec<V> = worlds
                .iter()
                .map(worlds::row)
                .collect();
            return Ok(V::List(vals![info, worlds]));
        }
        "players" => return Ok(V::List(server()?.get_all_players().iter().map(player_info).collect())),
        "events" => crate::want_events(arg(0).list()),
        "commands" => crate::register_commands(arg(0).list()),
        "commands.resend" => crate::resend_commands(),
        "ready" => crate::ready(),
        "enabled" | "failed" => crate::plugin_status(op, a),

        "packets" => crate::packets::enable(!arg(0).is_null()),
        "net.versions" => crate::packets::versions(arg(0).list()),
        "p.conn" => return Ok((player(id)?.as_java().ok_or("not a Java client")?.get_connection_id() as i64).into()),
        "c.receive" => if let (Some(j), Some((n, b))) = (crate::packets::owner(arg(0).int()), crate::packets::split(arg(1).bytes())) { j.receive_raw_packet(n, b); },
        "c.send" | "c.first" => if let (Some(j), Some((n, b))) = (crate::packets::owner(arg(0).int()), crate::packets::split(arg(1).bytes())) { j.send_raw_packet(n, b); },
        "c.close" => if let Some(j) = crate::packets::owner(arg(0).int()) {
            j.kick(JavaKickOptions { reason: TextComponent::text("Disconnected"), log_to_console: false, teardown_policy: SocketTeardownPolicy::Graceful });
        },

        "s.op" => return Ok(player(id).map_or_else(|_| parse_uuid(id).is_some_and(|u| server().is_ok_and(|s| s.get_op_manager().is_op(u))), |p| is_op(&p)).into()),
        "s.world" => return worlds::create(a),
        "w.generator" => world(id)?.set_chunk_generator(arg(1).int() as u32),
        "s.unload" => { state().worlds.lock().unwrap().remove(id); server()?.unload_world(&worlds::folder(id))?; }
        "s.tps" => return Ok(server()?.get_tps().into()),
        "s.mspt" => return Ok(server()?.get_mspt().into()),
        "s.motd" => return Ok(server()?.get_motd().into()),
        "s.whitelist" => return Ok(server()?.has_whitelist().into()),
        "s.exec" if a.len() > 2 => return Ok(V::List(server()?.execute_command_as(arg(1).str(), arg(0).str()).iter().map(|t| t.to_json().into()).collect())),
        "s.exec" => {
            let sender = if arg(0).is_null() {
                CommandSender::Console
            } else {
                CommandSender::Player(parse_uuid(id).and_then(|u| server().ok()?.get_player_by_uuid(u)).ok_or("player is not online")?)
            };
            server()?.execute_command(arg(1).str(), sender);
            return Ok(true.into());
        }

        "p.msg" if arg(2).bool() => player(id)?.show_actionbar(text(arg(1).str())),
        "p.msg" => player(id)?.send_system_message(text(arg(1).str()), false),
        "p.payload" => player(id)?.as_java().ok_or("not a Java client")?.send_custom_payload(arg(1).str(), arg(2).bytes()),
        "p.title" => {
            let p = player(id)?;
            p.send_title_animation(arg(3).int() as i32, arg(4).int() as i32, arg(5).int() as i32);
            p.show_subtitle(text(arg(2).str()));
            p.show_title(text(arg(1).str()));
        }
        "p.notitle" => player(id)?.reset_title(),
        "p.tablist" => player(id)?.set_tab_list_header_footer(text(arg(1).str()), text(arg(2).str())),
        "p.listname" => player(id)?.set_tab_list_name((!arg(1).is_null()).then(|| text(arg(1).str()))),
        "p.order" => player(id)?.set_tab_list_order(arg(1).int() as i32),
        "p.sign" => player(id)?.open_sign_editor(BlockPos { x: arg(1).int() as i32, y: arg(2).int() as i32, z: arg(3).int() as i32 }, arg(4).bool()),
        "p.cooldown" => player(id)?.start_cooldown(arg(1).str(), arg(2).int() as i32),
        "p.speed" => { let (p, v) = (player(id)?, arg(2).num() as f32); if arg(1).str() == "fly" { p.set_fly_speed(v) } else { p.set_walk_speed(v) } }
        "p.move" => { let (p, v) = (player(id)?, arg(2).bool()); match arg(1).str() { "sneak" => p.set_sneaking(v), "sprint" => p.set_sprinting(v), _ => p.set_sleeping_ignored(v) } }
        "p.swing" => player(id)?.swing_hand(if arg(1).bool() { Hand::Left } else { Hand::Right }),
        "p.transfer" => { player(id)?.transfer(arg(1).str(), arg(2).int() as u16); }
        "p.time" => { let p = player(id)?; if arg(1).is_null() { p.reset_player_time() } else if arg(2).is_null() { p.set_player_time(arg(1).int() as u64, false) } else { p.set_player_time(arg(2).int() as u64, true) } }
        "p.weather" => { let p = player(id)?; if arg(1).is_null() { p.reset_player_weather() } else { p.set_player_weather(if arg(1).bool() { PlayerWeather::Downfall } else { PlayerWeather::Clear }) } }
        "p.complete" => {
            let (p, l) = (player(id)?, arg(2).list().iter().map(|x| x.str().to_string()).collect::<Vec<_>>());
            match arg(1).str() { "add" => p.add_custom_chat_completions(&l), "remove" => p.remove_custom_chat_completions(&l), _ => p.set_custom_chat_completions(&l) }
        }
        "p.pack" => player(id)?.as_java().ok_or("not a Java client")?.send_resource_pack(JavaResourcePack {
            id: parse_uuid(arg(1).str()).ok_or("bad uuid")?, url: arg(2).str().into(), hash: arg(3).str().into(), forced: arg(4).bool(), prompt_message: (!arg(5).is_null()).then(|| text(arg(5).str())),
        }),
        "p.unpack" => { let j = player(id)?.as_java().ok_or("not a Java client")?; if arg(1).is_null() { j.clear_resource_packs() } else { j.remove_resource_pack(parse_uuid(arg(1).str()).ok_or("bad uuid")?) } }
        "p.setbed" => {
            let (p, at) = (player(id)?, arg(1));
            if at.is_null() { p.clear_respawn_location() } else {
                p.set_respawn_location_full(new_world(at.at(0).str())?, BlockPos { x: at.at(1).num().floor() as i32, y: at.at(2).num().floor() as i32, z: at.at(3).num().floor() as i32 }, at.at(4).num() as f32, at.at(5).num() as f32, arg(2).bool());
            }
        }
        "p.sound" => {
            let at = arg(1);
            player(id)?.play_custom_sound_at((at.at(1).num(), at.at(2).num(), at.at(3).num()), arg(2).str(), category(arg(3).str()), arg(4).num() as f32, arg(5).num() as f32);
        }
        "p.loc" => return Ok(here(&*player(id)?)),
        "p.tp" => {
            let (p, at) = (player(id)?, arg(1));
            let to = (at.at(1).num(), at.at(2).num(), at.at(3).num());
            state().causes.lock().unwrap().insert(id.into(), arg(2).str().into());
            // `teleport_world` would deadlock: it holds the plugin store while the teleport event waits for it.
            p.teleport(to, Some(at.at(4).num() as f32), Some(at.at(5).num() as f32), new_world(at.at(0).str())?);
            // An event may have refused it.
            let refused = state().causes.lock().unwrap().remove(id).is_some_and(|c| c == "refused");
            return Ok((!refused).into());
        }
        "p.vel" => { let v = player(id)?.as_entity().get_velocity(); return Ok(V::List(vals![v.0, v.1, v.2])); }
        "p.setvel" => player(id)?.set_velocity((arg(1).num(), arg(2).num(), arg(3).num())),
        "p.bed" => {
            return Ok(player(id)?.get_respawn_location_full().and_then(|(w, b, yaw, pitch)| {
                let w = server().ok()?.get_all_worlds().into_iter().find(|x| world_name(x) == w || full(&x.get_dimension()) == full(&w))?;
                Some(place(&w, (f64::from(b.x) + 0.5, f64::from(b.y), f64::from(b.z) + 0.5), yaw, pitch))
            }).unwrap_or(V::Null));
        }
        "p.get" => return get(&*player(id)?, arg(1).str()),
        "p.set" => set(&*player(id)?, arg(1).str(), arg(2))?,
        "p.sight" => { let (p, other) = (player(id)?, parse_uuid(arg(1).str()).and_then(|u| server().ok()?.get_player_by_uuid(u)).ok_or("player is not online")?); if arg(2).bool() { p.show_player(other) } else { p.hide_player(other) } }
        "p.stat" => return Ok(player(id)?.get_statistic(category_of(arg(1).str())?, stat_id(arg(2))?).into()),
        "p.setstat" => player(id)?.set_statistic(category_of(arg(1).str())?, stat_id(arg(2))?, arg(3).int() as i32),
        "p.mode" => return Ok(match player(id)?.get_gamemode() {
            GameMode::Survival => "SURVIVAL", GameMode::Creative => "CREATIVE", GameMode::Adventure => "ADVENTURE", GameMode::Spectator => "SPECTATOR",
        }.into()),
        "p.setmode" => { player(id)?.set_gamemode(match arg(1).str() {
            "CREATIVE" => GameMode::Creative, "ADVENTURE" => GameMode::Adventure, "SPECTATOR" => GameMode::Spectator, _ => GameMode::Survival,
        }); }
        "p.locale" => return Ok(player(id)?.get_locale().into()),
        "p.kick" => match player(id)?.as_java() {
            Some(j) => j.kick(JavaKickOptions { reason: text(arg(1).str()), log_to_console: true, teardown_policy: SocketTeardownPolicy::Graceful }),
            None => return Err("kicking this kind of client is not supported".into()),
        },
        "p.chat" => {
            let (p, m) = (player(id)?, arg(1).str());
            if let Some(c) = m.strip_prefix('/') { p.perform_command(c); } else { p.chat(m); }
        }
        // Commands the player may not see, as decided by plugin permissions.
        "p.allow" => {
            let p = player(id)?;
            for x in arg(1).list() { p.set_permission(&crate::command_node(x.at(0).str()), x.at(1).bool()); }
            crate::resend_commands();
        }
        "p.gui" => {
            let screen = match arg(1).str() {
                "9" => Screen::Generic9x1, "18" => Screen::Generic9x2, "27" => Screen::Generic9x3, "36" => Screen::Generic9x4, "45" => Screen::Generic9x5, "54" => Screen::Generic9x6,
                "WORKBENCH" => Screen::Crafting, "HOPPER" => Screen::Hopper, "DISPENSER" | "DROPPER" => Screen::Generic3x3, "ANVIL" => Screen::Anvil, "GRINDSTONE" => Screen::Grindstone,
                "ENCHANTING" => Screen::Enchantment, "SMITHING" => Screen::Smithing, "LOOM" => Screen::Loom, "CARTOGRAPHY" => Screen::CartographyTable, "STONECUTTER" => Screen::Stonecutter,
                "FURNACE" => Screen::Furnace, "BLAST_FURNACE" => Screen::BlastFurnace, "SMOKER" => Screen::Smoker, "BREWING" => Screen::BrewingStand, "SHULKER_BOX" => Screen::ShulkerBox,
                "BARREL" => Screen::Generic9x3, "MERCHANT" => Screen::Merchant, "BEACON" => Screen::Beacon, "LECTERN" => Screen::Lectern, "CRAFTER" => Screen::Crafter3x3,
                x => return Err(format!("menu {x} is not supported")),
            };
            let gui = Gui::new(screen, text(arg(2).str()));
            for (i, v) in arg(3).list().iter().enumerate() { if let Some(s) = stack(v, None)? { gui.set_item(i as u32, s); } }
            // Clicks are answered by the plugins, one by one.
            // What a merchant sells: level, experience, progress shown, restocks, recipes.
            if let [level, xp, progress, restock, recipes] = arg(4).list() { gui.set_offers(&nbt::decode(recipes.bytes())?, level.int() as i32, xp.int() as i32, progress.bool(), restock.bool())?; }
            gui.set_allow_grab_items(true);
            gui.set_allow_put_items(true);
            let p = player(id)?;
            let content = gui.get_inventory();
            p.open_gui(gui);
            state().menus.lock().unwrap().insert(id.into(), Arc::new(content));
        }
        "p.guititle" => player(id)?.set_inventory_title(text(arg(1).str())),
        "p.guiall" => return Ok(menu(id)),
        "p.guiset" => if let Some(g) = state().menus.lock().unwrap().get(id) {
            g.set_item(arg(1).int() as u32, stack(arg(2), None)?);
        },
        "p.closegui" => { state().menus.lock().unwrap().remove(id); player(id)?.close_inventory(); }

        "i.get" => return try_item(player(id)?.get_inventory_item(slot(arg(1))?)),
        "i.all" => { let p = player(id)?; return Ok(V::List((0..41).map(|s| try_item(p.get_inventory_item(s))).collect::<Result<_,_>>()?)); }
        "i.set" => { let (p, s) = (player(id)?, slot(arg(1))?); let v = stack(arg(2), p.get_inventory_item(s))?; p.set_inventory_item(s, v); p.get_inventory().sync(); }
        "i.cursor" => return try_item(player(id)?.get_inventory().get_cursor_item()),
        "i.setcursor" => { let p = player(id)?; let old = p.get_inventory().get_cursor_item(); p.get_inventory().set_cursor_item(stack(arg(1), old)?); }
        "i.held" => return Ok(i32::from(player(id)?.get_selected_slot()).into()),
        "i.sethold" => player(id)?.get_inventory().set_selected_slot(arg(1).int() as u8),

        "blocks" => return Ok(crate::blocks::table()),
        "w.ids" => return Ok(crate::blocks::read(&*world(id)?, arg(1).int() as i32, arg(2).int() as i32, arg(3).int() as i32, (arg(4).int() as i32, arg(5).int() as i32, arg(6).int() as i32))),
        "w.put" => {
            let flags = if arg(2).bool() { BlockFlags::NOTIFY_NEIGHBORS | BlockFlags::NOTIFY_LISTENERS } else { BlockFlags::NOTIFY_LISTENERS | BlockFlags::FORCE_STATE };
            crate::blocks::write(&*world(id)?, arg(1).bytes(), flags);
        }
        "b.nbt" => return Ok(world(id)?.get_block_entity_nbt(block()).map_or(V::Null, V::Bytes)),
        "b.setnbt" => world(id)?.set_block_entity_nbt(block(), arg(4).bytes())?,
        "b.get" => { let s = world(id)?.get_block_state(block()); return Ok(state_string(&s.block_name, &s.properties).into()); }
        "b.set" => {
            let flags = if arg(5).bool() { BlockFlags::NOTIFY_NEIGHBORS | BlockFlags::NOTIFY_LISTENERS } else { BlockFlags::NOTIFY_LISTENERS | BlockFlags::FORCE_STATE };
            world(id)?.set_block_state(block(), parse_state(arg(4).str())?, flags);
        }
        "b.break" => return Ok(world(id)?.break_block(block(), true, BlockFlags::NOTIFY_NEIGHBORS | BlockFlags::NOTIFY_LISTENERS).into()),

        "w.spawn" => {
            let w = world(id)?;
            let s = w.get_spawn_location();
            return Ok(place(&w, (f64::from(s.pos.x), f64::from(s.pos.y), f64::from(s.pos.z)), s.yaw, s.pitch));
        }
        "w.setspawn" => world(id)?.set_spawn_location(WorldSpawnLocation { pos: block(), yaw: arg(4).num() as f32, pitch: arg(5).num() as f32 }),
        "w.top" => {
            let (w, x, z) = (world(id)?, arg(1).int() as i32, arg(2).int() as i32);
            if !w.is_chunk_loaded(x >> 4, z >> 4) { crate::held::load(&w, x >> 4, z >> 4, true); }
            return Ok(w.get_motion_blocking_height(x, z).into());
        }
        "w.time" => return Ok((world(id)?.get_time_of_day() as i64).into()),
        "w.settime" => world(id)?.set_time_of_day(arg(1).int().max(0) as u64),
        "w.rain" => return Ok(world(id)?.is_raining().into()),
        "w.setrain" => world(id)?.set_raining(arg(1).bool()),
        "w.thunder" => return Ok(world(id)?.is_thundering().into()),
        "w.setthunder" => world(id)?.set_thundering(arg(1).bool()),
        "w.loaded" => return Ok(world(id)?.is_chunk_loaded(arg(1).int() as i32, arg(2).int() as i32).into()),
        "w.difficulty" => return Ok(match world(id)?.get_difficulty() {
            WorldDifficulty::Peaceful => "PEACEFUL", WorldDifficulty::Easy => "EASY", WorldDifficulty::Normal => "NORMAL", WorldDifficulty::Hard => "HARD",
        }.into()),
        "w.border" => {
            let b = world(id)?.get_border();
            return Ok(V::List(vals![b.get_center_x(), b.get_center_z(), b.get_diameter(), b.get_warning_distance(), b.get_warning_time(), b.get_damage_buffer(), b.get_damage_amount(), b.get_target_diameter()]));
        }
        "w.setborder" => {
            let (b, v) = (world(id)?.get_border(), arg(2).num());
            match arg(1).str() {
                "center" => b.set_center(v, arg(3).num()),
                "size" => b.set_diameter(v, (arg(3).int() > 0).then(|| arg(3).int() as u64)),
                "distance" => b.set_warning_distance(v as i32),
                "time" => b.set_warning_time(v as i32),
                "buffer" => b.set_damage_buffer(v),
                _ => b.set_damage_amount(v),
            }
        }
        "w.load" | "w.make" => return Ok(crate::held::load(&*world(id)?, arg(1).int() as i32, arg(2).int() as i32, arg(3).bool()).into()),
        "w.sound" => {
            let at = arg(0);
            world(at.at(0).str())?.play_custom_sound(arg(1).str(), category(arg(2).str()), (at.at(1).num(), at.at(2).num(), at.at(3).num()), arg(3).num() as f32, arg(4).num() as f32);
        }
        op if op.starts_with("w.") => return worlds::exec(&op[2..],a),
        _ => return Err(format!("operation {op} is not supported")),
    }
    Ok(V::Null)
}

/// The list of operators must not be read for a player who is there: `/op` holds it while it updates that player,
/// which can wait for the plugins.
fn is_op(p: &Player) -> bool { p.get_permission_level() != PermissionLevel::Zero }

fn get(p: &Player, what: &str) -> R {
    let yes = |b: bool| V::from(i32::from(b));
    Ok(match what {
        "health" => p.get_health().into(),
        "maxhealth" => p.get_max_health().into(),
        "food" => i32::from(p.get_food_level()).into(),
        "saturation" => p.get_saturation().into(),
        "exhaustion" => p.get_exhaustion().into(),
        "level" => p.get_experience_level().into(),
        "exp" => p.get_experience_progress().into(),
        "totalexp" => p.get_experience_points().into(),
        "fire" => p.as_entity().get_fire_ticks().into(),
        "fall" => p.as_entity().get_fall_distance().into(),
        "ping" => p.get_ping().into(),
        "flying" => yes(p.is_flying()),
        "allowflight" => yes(p.get_abilities().allow_flying),
        "sneaking" => yes(p.is_sneaking()),
        "sprinting" => yes(p.is_sprinting()),
        "ground" => yes(p.is_on_ground()),
        "sleeping" => yes(p.is_sleeping()),
        "op" => yes(is_op(p)),
        _ => return Err(format!("property {what} is not supported")),
    })
}

fn set(p: &Player, what: &str, v: &V) -> Result<(), String> {
    let (n, f) = (v.int() as i32, v.num() as f32);
    match what {
        // As in Bukkit, no health left is a death like any other, with its message.
        "health" => { if f <= 0.0 { entities::kill(&p.as_entity()); } if f > 0.0 || p.get_health() > 0.0 { p.set_health(f); } }
        "food" => {
            // Food given by a plugin raises no event, else a plugin which sets it in that event never ends.
            FOOD_SET.store(true, std::sync::atomic::Ordering::Relaxed);
            p.set_food_level(n.clamp(0, 20) as u8);
            FOOD_SET.store(false, std::sync::atomic::Ordering::Relaxed);
        }
        "saturation" => p.set_saturation(f),
        "exhaustion" => p.set_exhaustion(f),
        "level" => p.set_experience_level(n),
        "exp" => p.set_experience_progress(f),
        "addexp" => p.add_experience_points(n),
        "addlevels" => p.add_experience_levels(n),
        "fire" => p.as_entity().set_fire_ticks(n),
        "fall" => p.as_entity().set_fall_distance(f),
        "flying" => p.set_flying(n != 0),
        "allowflight" => p.set_allow_flight(n != 0),
        "damage" => p.damage(f, DamageType::Generic),
        "op" => {
            let ops = server()?.get_op_manager();
            if n != 0 { ops.op_player(&p.get_name(), p.get_id(), PermissionLevel::Four, false) } else { ops.deop_player(p.get_id()); }
        }
        _ => return Err(format!("changing {what} is not supported")),
    }
    Ok(())
}
