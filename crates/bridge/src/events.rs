//! Server events handed to plugins.
use crate::{
    api::pumpkin::plugin::{
        common::{BlockPos, ClickType, Hand},
        event::{Event, EventType, InteractAction},
        player::Player,
        world::BlockDirection,
    },
    link::V,
    ops::{place, text, uuid, world_name},
    state, vals,
};
use std::{sync::Arc, time::{Duration, Instant}};

pub const JOIN: u32 = 1;
pub const QUIT: u32 = 2;
pub const TICK: u32 = 3;
pub const COMMAND: u32 = 11;
pub const CONSOLE: u32 = 22;

/// Wire name, handler id, server event.
pub const TABLE: &[(&str, u32, EventType)] = &[
    ("chat", 10, EventType::PlayerChat),
    ("break", 12, EventType::BlockBreak),
    ("place", 13, EventType::BlockPlace),
    ("teleport", 14, EventType::PlayerTeleport),
    ("move", 15, EventType::PlayerMove),
    ("interact", 16, EventType::PlayerInteract),
    ("damage", 17, EventType::EntityDamage),
    ("death", 18, EventType::PlayerDeath),
    ("respawn", 19, EventType::PlayerRespawn),
    ("click", 20, EventType::InventoryClick),
    ("close", 21, EventType::InventoryClose),
];

fn ask(name: &str, args: Vec<V>) -> Option<V> { crate::ask("event", &[name.into(), V::List(args)]) }
fn id(p: &Player) -> V { uuid(p.get_id()).into() }
fn at(b: BlockPos) -> [V; 3] { [b.x.into(), b.y.into(), b.z.into()] }
fn pos(v: &V) -> (f64, f64, f64) { (v.at(1).num(), v.at(2).num(), v.at(3).num()) }

pub fn handle(event_id: u32, e: &Event) -> Result<(), ()> {
    if event_id >= crate::packets::RECEIVED { return crate::packets::handle(event_id, e).map(|_| ()); }
    match event_id {
        TICK => { crate::next_tick(); }
        JOIN => {
            let mut d = e.get_player_join()?;
            // A second handle, kept while the player is connected.
            state().players.lock().unwrap().insert(uuid(d.player.get_id()), Arc::new(e.get_player_join()?.player));
            if let Some(r) = ask("join", vals![crate::ops::player_info(&d.player), d.join_message.to_json()]) {
                if r.is_null() { d.cancelled = true } else { d.join_message = text(r.str()) }
            }
            e.set_player_join(d)?;
        }
        QUIT => {
            let mut d = e.get_player_leave()?;
            let who = uuid(d.player.get_id());
            state().players.lock().unwrap().insert(who.clone(), Arc::new(e.get_player_leave()?.player));
            if let Some(r) = ask("quit", vals![who.as_str(), d.leave_message.to_json()]) {
                if r.is_null() { d.cancelled = true } else { d.leave_message = text(r.str()) }
            }
            state().players.lock().unwrap().remove(&who);
            state().menus.lock().unwrap().remove(&who);
            e.set_player_leave(d)?;
        }
        10 => {
            let mut d = e.get_player_chat()?;
            if let Some(r) = ask("chat", vec![id(&d.player), d.message.as_str().into()]) {
                if r.is_null() {
                    d.cancelled = true;
                } else if r.at(1).is_null() {
                    d.message = r.at(0).str().into();
                } else {
                    // The plugin made its own line: the server must not add its own.
                    for t in r.at(1).list() {
                        if let Ok(p) = crate::ops::player(t.at(0).str()) { p.send_system_message(text(t.at(1).str()), false); }
                    }
                    crate::log(1, &text(r.at(2).str()).to_pretty_console());
                    d.cancelled = true;
                }
            }
            e.set_player_chat(d)?;
        }
        11 => {
            let mut d = e.get_player_command_preprocess()?;
            let first = d.command.trim_start_matches('/').split(' ').next().unwrap_or("").trim_start_matches("minecraft:").to_string();
            if first == "tp" || first == "teleport" { *state().teleport_command.lock().unwrap() = Some(Instant::now()); }
            let slash = d.command.starts_with('/');
            let line = if slash { d.command.clone() } else { format!("/{}", d.command) };
            if let Some(r) = ask("command", vec![id(&d.player), line.into()]) {
                d.cancelled |= r.at(0).bool();
                let c = r.at(1).str();
                d.command = if slash { c.into() } else { c.strip_prefix('/').unwrap_or(c).into() };
            }
            // Plugin commands come before those of the server, whatever their name.
            if !d.cancelled {
                let c = d.command.trim_start_matches('/').to_string();
                let first = c.split(' ').next().unwrap_or("").to_lowercase();
                if crate::is_plugin_command(&first) {
                    crate::log(1, &format!("{} issued server command: /{c}", d.player.get_name()));
                    // False: the player may not know it, the server answers as for any unknown command.
                    d.cancelled = crate::ask("command", &[id(&d.player), c.into()]).is_some_and(|r| r.bool());
                }
            }
            e.set_player_command_preprocess(d)?;
        }
        12 => {
            let mut d = e.get_block_break()?;
            let Some(p) = &d.player else { return Ok(()) };
            let [x, y, z] = at(d.block_pos);
            if let Some(r) = ask("break", vec![id(p), world_name(&d.target_world).into(), x, y, z, d.exp.into(), d.should_drop.into()]) {
                d.cancelled |= r.at(0).bool();
                d.exp = r.at(1).int().max(0) as u32;
                d.should_drop = r.at(2).bool();
            }
            e.set_block_break(d)?;
        }
        13 => {
            let mut d = e.get_block_place()?;
            let [x, y, z] = at(d.block_pos);
            if let Some(r) = ask("place", vec![id(&d.player), world_name(&d.player.get_world()).into(), x, y, z, d.block_placed.as_str().into()]) {
                d.cancelled |= r.at(0).bool();
            }
            e.set_block_place(d)?;
        }
        14 => {
            let mut d = e.get_player_teleport()?;
            let who = uuid(d.player.get_id());
            // The server also places players who join or come back to life.
            if d.player.get_health() <= 0.0 || !state().players.lock().unwrap().contains_key(&who) { return Ok(()); }
            let returning = state().dead.lock().unwrap().get(&who).is_some_and(|t| t.is_none_or(|t| t.elapsed() < Duration::from_millis(500)));
            let cause = state().causes.lock().unwrap().get(&who).cloned();
            let typed = state().teleport_command.lock().unwrap().is_some_and(|t| t.elapsed() < Duration::from_millis(250));
            if returning && cause.is_none() && !typed { return Ok(()); }
            let (w, yaw, pitch) = (d.player.get_world(), d.player.get_yaw(), d.player.get_pitch());
            let args = vals![who.as_str(), place(&w, d.from_position, yaw, pitch), place(&w, d.to_position, yaw, pitch), cause.as_deref().unwrap_or(if typed { "COMMAND" } else { "UNKNOWN" })];
            if let Some(r) = ask("teleport", args) {
                d.cancelled |= r.at(0).bool();
                if !r.at(1).is_null() { d.to_position = pos(r.at(1)); }
            }
            if d.cancelled && cause.is_some() { state().causes.lock().unwrap().insert(who, "refused".into()); }
            e.set_player_teleport(d)?;
        }
        15 => {
            let mut d = e.get_player_move()?;
            let (w, yaw, pitch) = (d.player.get_world(), d.player.get_yaw(), d.player.get_pitch());
            if let Some(r) = ask("move", vec![id(&d.player), place(&w, d.from_position, yaw, pitch), place(&w, d.to_position, yaw, pitch), V::Null]) {
                d.cancelled |= r.at(0).bool();
                if !r.at(1).is_null() { d.to_position = pos(r.at(1)); }
            }
            e.set_player_move(d)?;
        }
        16 => {
            let mut d = e.get_player_interact()?;
            let action = match d.action {
                InteractAction::LeftClickBlock => "LEFT_CLICK_BLOCK",
                InteractAction::LeftClickAir => "LEFT_CLICK_AIR",
                InteractAction::RightClickAir => "RIGHT_CLICK_AIR",
                InteractAction::RightClickBlock => "RIGHT_CLICK_BLOCK",
            };
            let [x, y, z] = d.clicked_pos.map_or([V::Null, V::Null, V::Null], at);
            let face = d.clicked_face.map(|f| match f {
                BlockDirection::Down => "DOWN",
                BlockDirection::Up => "UP",
                BlockDirection::North => "NORTH",
                BlockDirection::South => "SOUTH",
                BlockDirection::West => "WEST",
                BlockDirection::East => "EAST",
            });
            let args = vec![id(&d.player), action.into(), world_name(&d.player.get_world()).into(), x, y, z, face.into(), matches!(d.hand, Hand::Left).into()];
            if let Some(r) = ask("interact", args) { d.cancelled |= r.bool(); }
            e.set_player_interact(d)?;
        }
        17 => {
            let mut d = e.get_entity_damage()?;
            let who = state().players.lock().unwrap().values().find(|p| p.as_entity().get_id() as i32 == d.entity_id).cloned();
            let Some(p) = who else { return Ok(()) };
            // A player just hurt is not hurt again by the same amount: plugins are not told either.
            if p.as_entity().as_living().is_some_and(|l| l.get_no_damage_ticks() > 10 && d.damage <= l.get_last_damage()) { return Ok(()); }
            let kind = crate::snake(&format!("{:?}", d.damage_type));
            let cause = match kind.trim_start_matches("damage_type::") {
                "fall" => "FALL", "player_attack" | "mob_attack" | "mob_attack_no_aggro" => "ENTITY_ATTACK", "arrow" | "trident" | "thrown" | "fireball" => "PROJECTILE",
                "in_fire" | "campfire" => "FIRE", "on_fire" => "FIRE_TICK", "lava" => "LAVA", "drown" => "DROWNING", "starve" => "STARVATION",
                "out_of_world" => "VOID", "magic" | "indirect_magic" => "MAGIC", "wither" => "WITHER", "cactus" | "sweet_berry_bush" | "stalagmite" => "CONTACT",
                "explosion" => "BLOCK_EXPLOSION", "player_explosion" => "ENTITY_EXPLOSION", "in_wall" => "SUFFOCATION", "cramming" => "CRAMMING",
                "fly_into_wall" => "FLY_INTO_WALL", "freeze" => "FREEZE", "hot_floor" => "HOT_FLOOR", "lightning_bolt" => "LIGHTNING", "thorns" => "THORNS",
                "dragon_breath" => "DRAGON_BREATH", "sonic_boom" => "SONIC_BOOM", "generic_kill" => "KILL", "outside_border" => "WORLD_BORDER",
                "falling_block" | "falling_anvil" | "falling_stalactite" => "FALLING_BLOCK", "dry_out" => "DRYOUT",
                _ => "CUSTOM",
            };
            if let Some(r) = ask("damage", vec![id(&p), cause.into(), d.damage.into()]) {
                d.cancelled |= r.at(0).bool();
                d.damage = r.at(1).num() as f32;
            }
            e.set_entity_damage(d)?;
        }
        18 => {
            let mut d = e.get_player_death()?;
            if let Some(r) = ask("death", vec![id(&d.player), d.death_message.to_json().into(), d.dropped_exp.into(), d.keep_inventory.into()]) {
                d.cancelled |= r.at(0).bool();
                // False: unchanged.
                if *r.at(1) != V::Bool(false) { d.death_message = if r.at(1).is_null() { text("\"\"") } else { text(r.at(1).str()) }; }
                d.dropped_exp = r.at(2).int() as i32;
                d.keep_inventory = r.at(3).bool();
            }
            if !d.cancelled { state().dead.lock().unwrap().insert(uuid(d.player.get_id()), None); }
            e.set_player_death(d)?;
        }
        19 => {
            let mut d = e.get_player_respawn()?;
            state().dead.lock().unwrap().insert(uuid(d.player.get_id()), Some(Instant::now()));
            if let Some(r) = ask("respawn", vec![id(&d.player), place(&d.respawned_world, d.position, d.yaw, d.pitch)]) && !r.is_null() {
                d.position = pos(&r);
                d.yaw = r.at(4).num() as f32;
                d.pitch = r.at(5).num() as f32;
            }
            e.set_player_respawn(d)?;
        }
        20 => {
            let mut d = e.get_inventory_click()?;
            if !state().menus.lock().unwrap().contains_key(&uuid(d.player.get_id())) { return Ok(()); }
            let kind = match d.click_type {
                ClickType::Left => "LEFT", ClickType::Right => "RIGHT", ClickType::ShiftLeft => "SHIFT_LEFT", ClickType::ShiftRight => "SHIFT_RIGHT",
                ClickType::Middle => "MIDDLE", ClickType::Drop => "DROP", ClickType::ControlDrop => "CONTROL_DROP", ClickType::DoubleClick => "DOUBLE_CLICK",
                ClickType::NumberKey => "NUMBER_KEY", ClickType::Unknown => "UNKNOWN",
            };
            if let Some(r) = ask("click", vec![id(&d.player), kind.into(), i32::from(d.raw_slot).into(), d.hotbar_button.into()]) { d.cancelled |= r.bool(); }
            e.set_inventory_click(d)?;
        }
        21 => {
            let d = e.get_inventory_close()?;
            let who = uuid(d.player.get_id());
            if state().menus.lock().unwrap().remove(&who).is_some() { ask("close", vals![who]); }
        }
        22 => {
            let mut d = e.get_server_command()?;
            if let Some(r) = ask("console", vec![d.command.as_str().into()]) {
                d.cancelled |= r.at(0).bool();
                d.command = r.at(1).str().into();
            }
            if !d.cancelled && crate::is_plugin_command(&d.command.split(' ').next().unwrap_or("").to_lowercase()) {
                d.cancelled = crate::ask("command", &[V::Null, d.command.as_str().into()]).is_some_and(|r| r.bool());
            }
            e.set_server_command(&d)?;
        }
        _ => {}
    }
    Ok(())
}
