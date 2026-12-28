//! Server events handed to plugins.
use crate::{
    ops::{self,info,entities::key},
    api::pumpkin::plugin::world::{self,World},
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
use std::sync::atomic::Ordering;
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
    ("player-exp-change", 30, EventType::PlayerExpChange),
    ("player-item-held", 31, EventType::PlayerItemHeld),
    ("player-changed-main-hand", 32, EventType::PlayerChangedMainHand),
    ("player-gamemode-change", 33, EventType::PlayerGamemodeChange),
    ("player-fish", 34, EventType::PlayerFish),
    ("player-interact-entity", 35, EventType::PlayerInteractEntity),
    ("player-toggle-sneak", 36, EventType::PlayerToggleSneak),
    ("player-toggle-flight", 37, EventType::PlayerToggleFlight),
    ("player-toggle-sprint", 38, EventType::PlayerToggleSprint),
    ("block-redstone", 39, EventType::BlockRedstone),
    ("block-burn", 40, EventType::BlockBurn),
    ("block-grow", 41, EventType::BlockGrow),
    ("server-list-ping", 42, EventType::ServerListPing),
    ("chunk-load", 43, EventType::ChunkLoad),
    ("entity-death", 44, EventType::EntityDeath),
    ("entity-spawn", 45, EventType::EntitySpawn),
    ("creature-spawn", 46, EventType::CreatureSpawn),
    ("entity-combust", 47, EventType::EntityCombust),
    ("entity-explode", 48, EventType::EntityExplode),
    ("entity-pickup-item", 49, EventType::EntityPickupItem),
    ("entity-target", 50, EventType::EntityTarget),
    ("entity-teleport", 51, EventType::EntityTeleport),
    ("player-item-consume", 52, EventType::PlayerItemConsume),
    ("player-drop-item", 53, EventType::PlayerDropItem),
    ("player-bed-enter", 54, EventType::PlayerBedEnter),
    ("player-bed-leave", 55, EventType::PlayerBedLeave),
    ("player-bucket-empty", 56, EventType::PlayerBucketEmpty),
    ("player-bucket-fill", 57, EventType::PlayerBucketFill),
    ("block-damage", 58, EventType::BlockDamage),
    ("block-ignite", 59, EventType::BlockIgnite),
    ("block-from-to", 60, EventType::BlockFromTo),
    ("block-form", 61, EventType::BlockForm),
    ("block-fade", 62, EventType::BlockFade),
    ("block-dispense", 63, EventType::BlockDispense),
    ("block-explode", 64, EventType::BlockExplode),
    ("block-physics", 65, EventType::BlockPhysics),
    ("block-piston-extend", 66, EventType::BlockPistonExtend),
    ("block-piston-retract", 67, EventType::BlockPistonRetract),
    ("sign-change", 68, EventType::SignChange),
    ("weather-change", 69, EventType::WeatherChange),
    ("thunder-change", 70, EventType::ThunderChange),
    ("world-load", 71, EventType::WorldLoad),
    ("world-unload", 72, EventType::WorldUnload),
    ("chunk-populate", 73, EventType::ChunkPopulate),
    ("chunk-unload", 74, EventType::ChunkUnload),
    ("world-init", 75, EventType::WorldInit),
    ("world-save", 76, EventType::WorldSave),
    ("craft-item", 77, EventType::CraftItem),
    ("furnace-smelt", 78, EventType::FurnaceSmelt),
    ("furnace-burn", 79, EventType::FurnaceBurn),
    ("furnace-extract", 80, EventType::FurnaceExtract),
    ("vehicle-create", 81, EventType::VehicleCreate),
    ("vehicle-damage", 82, EventType::VehicleDamage),
    ("vehicle-destroy", 83, EventType::VehicleDestroy),
    ("vehicle-enter", 84, EventType::VehicleEnter),
    ("vehicle-exit", 85, EventType::VehicleExit),
    ("vehicle-move", 86, EventType::VehicleMove),
    ("vehicle-update", 87, EventType::VehicleUpdate),
    ("prepare-item-enchant", 88, EventType::PrepareItemEnchant),
    ("enchant-item", 89, EventType::EnchantItem),
    ("leaves-decay", 90, EventType::LeavesDecay),
    ("entity-change-block", 91, EventType::EntityChangeBlock),
    ("entity-drop-item", 93, EventType::EntityDropItem),
    ("entity-target-living-entity", 94, EventType::EntityTargetLivingEntity),
    ("projectile-hit", 95, EventType::ProjectileHit),
    ("async-player-pre-login", 97, EventType::AsyncPlayerPreLogin),
    ("player-advancement-done", 98, EventType::PlayerAdvancementDone),
    ("player-changed-world", 99, EventType::PlayerChangedWorld),
    ("player-kick", 100, EventType::PlayerKick),
    ("player-level-change", 101, EventType::PlayerLevelChange),
    ("player-statistic-increment", 102, EventType::PlayerStatisticIncrement),
    ("player-swap-hands", 103, EventType::PlayerSwapHands),
    ("player-velocity", 104, EventType::PlayerVelocity),
    ("entity-regain-health", 106, EventType::EntityRegainHealth),
    ("entity-air-change", 107, EventType::EntityAirChange),
    ("entity-mount", 108, EventType::EntityMount),
    ("entity-dismount", 109, EventType::EntityDismount),
    ("entity-toggle-glide", 110, EventType::EntityToggleGlide),
    ("entity-toggle-swim", 111, EventType::EntityToggleSwim),
    ("player-item-damage", 112, EventType::PlayerItemDamage),
    ("entity-breed", 113, EventType::EntityBreed),
    ("entity-tame", 114, EventType::EntityTame),
    ("explosion-prime", 115, EventType::ExplosionPrime),
    ("item-despawn", 116, EventType::ItemDespawn),
    ("item-merge", 117, EventType::ItemMerge),
    ("player-item-break", 118, EventType::PlayerItemBreak),
    ("block-spread", 119, EventType::BlockSpread),
    ("player-pre-login", 120, EventType::PlayerPreLogin),
    ("player-interact-at-entity", 121, EventType::PlayerInteractAtEntity),
    ("player-egg-throw", 122, EventType::PlayerEggThrow),
    ("player-animation", 123, EventType::PlayerAnimation),
    ("payload", 190, EventType::PlayerCustomPayload),
    ("player-locale-change", 124, EventType::PlayerLocaleChange),
    ("player-resource-pack-status", 191, EventType::PlayerResourcePackStatus),
    ("entity-break-door", 125, EventType::EntityBreakDoor),
    ("entity-interact", 126, EventType::EntityInteract),
    ("entity-enter-block", 127, EventType::EntityEnterBlock),
    ("entity-combust-by-entity", 128, EventType::EntityCombustByEntity),
    ("entity-combust-by-block", 129, EventType::EntityCombustByBlock),
    ("firework-explode", 130, EventType::FireworkExplode),
    ("entity-remove", 131, EventType::EntityRemove),
    ("entity-resurrect", 132, EventType::EntityResurrect),
    ("sheep-regrow-wool", 133, EventType::SheepRegrowWool),
    ("slime-split", 134, EventType::SlimeSplit),
    ("food-level-change", 135, EventType::FoodLevelChange),
    ("block-exp", 136, EventType::BlockExp),
    ("block-damage-abort", 137, EventType::BlockDamageAbort),
    ("time-skip", 138, EventType::TimeSkip),
    ("player-recipe-discover", 139, EventType::PlayerRecipeDiscover),
    ("player-harvest-block", 140, EventType::PlayerHarvestBlock),
    ("player-shear-entity", 141, EventType::PlayerShearEntity),
    ("player-leash-entity", 142, EventType::PlayerLeashEntity),
    ("player-unleash-entity", 143, EventType::PlayerUnleashEntity),
    ("player-register-channel", 144, EventType::PlayerRegisterChannel),
    ("player-unregister-channel", 145, EventType::PlayerUnregisterChannel),
    ("vehicle-block-collision", 146, EventType::VehicleBlockCollision),
    ("vehicle-entity-collision", 147, EventType::VehicleEntityCollision),
    ("player-portal", 148, EventType::PlayerChangeWorld),
    ("player-login", 150, EventType::PlayerLogin),
    ("server-load", 151, EventType::ServerLoad),
    ("spawn-change", 152, EventType::SpawnChange),
    ("entity-block-form", 153, EventType::EntityBlockForm),
    ("entity-exhaustion", 154, EventType::EntityExhaustion),
    ("entities-load", 155, EventType::EntitiesLoad),
    ("entities-unload", 156, EventType::EntitiesUnload),
    ("block-fertilize", 157, EventType::BlockFertilize),
    ("trade-select", 158, EventType::TradeSelect),
];

fn ask(name: &str, args: Vec<V>) -> Option<V> { crate::ask("event", &[name.into(), V::List(args)]) }
fn id(p: &Player) -> V { uuid(p.get_id()).into() }
fn at(b: BlockPos) -> [V; 3] { [b.x.into(), b.y.into(), b.z.into()] }
fn pos(v: &V) -> (f64, f64, f64) { (v.at(1).num(), v.at(2).num(), v.at(3).num()) }

fn row(world:Option<&World>,n:i32)->V {
    if let Some(w)=world && let Some(e)=w.get_entity_by_id(n){return info(&e)}
    let p=state().players.lock().unwrap().values().find(|p|p.as_entity().get_id() as i32==n).cloned();
    if let Some(p)=p {return info(&p.as_entity())}
    state().server.get().and_then(|s|s.get_all_worlds().into_iter().find_map(|w|w.get_entity_by_id(n))).as_ref().map(info).into()
}
fn point(p:(f64,f64,f64))->V { V::List(vals![p.0,p.1,p.2]) }
fn xyz(v:&V)->(f64,f64,f64) { (v.at(0).num(),v.at(1).num(),v.at(2).num()) }
fn block(p:BlockPos)->V { V::List(at(p).to_vec()) }
fn read_block(v:&V)->BlockPos { BlockPos{x:v.at(0).int() as i32,y:v.at(1).int() as i32,z:v.at(2).int() as i32} }
fn state_name(id:u16)->String {
    world::block_state_to_info(id).map(|s|ops::state_string(&s.name,&s.properties)).unwrap_or_else(||"minecraft:air".into())
}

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
            if let Some(j) = d.player.as_java() { crate::packets::left(j.get_connection_id() as i64); }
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
            // The server gives what follows the first slash: "//wand" arrives as "/wand".
            if let Some(r) = ask("command", vec![id(&d.player), format!("/{}", d.command).into()]) {
                d.cancelled |= r.at(0).bool();
                let c = r.at(1).str();
                d.command = c.strip_prefix('/').unwrap_or(c).into();
            }
            // Plugin commands come before those of the server, whatever their name.
            if !d.cancelled {
                let c = d.command.clone();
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
            state().teleports.lock().unwrap().insert(who.clone(), (Instant::now(), d.to_position));
            let args = vals![who.as_str(), place(&w, d.from_position, yaw, pitch), place(&w, d.to_position, yaw, pitch), cause.as_deref().unwrap_or(if typed { "COMMAND" } else { "UNKNOWN" })];
            if let Some(r) = ask("teleport", args) {
                d.cancelled |= r.at(0).bool();
                if !r.at(1).is_null() { d.to_position = pos(r.at(1)); }
            }
            if d.cancelled { state().teleports.lock().unwrap().remove(&who); } else { state().teleports.lock().unwrap().insert(who.clone(), (Instant::now(), d.to_position)); }
            if d.cancelled && cause.is_some() { state().causes.lock().unwrap().insert(who, "refused".into()); }
            e.set_player_teleport(d)?;
        }
        15 => {
            let mut d = e.get_player_move()?;
            // Sent by the client before it knew of the teleport plugins were just told about.
            {
                let (who, mut all) = (uuid(d.player.get_id()), state().teleports.lock().unwrap());
                if let Some((at, to)) = all.get(&who) {
                    let (dx, dy, dz) = (d.from_position.0 - to.0, d.from_position.1 - to.1, d.from_position.2 - to.2);
                    if dx * dx + dy * dy + dz * dz > 1.0 && at.elapsed() < Duration::from_secs(3) { return Ok(()); }
                    all.remove(&who);
                }
            }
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
            if crate::ops::entities::KILLING.load(std::sync::atomic::Ordering::Relaxed) { return Ok(()); }
            let mut d = e.get_entity_damage()?;
            let victim=row(Some(&d.target_world),d.entity_id);
            if victim.is_null(){return Ok(())}
            if let Some(e)=d.target_world.get_entity_by_id(d.entity_id)
                && e.as_living().is_some_and(|l| l.get_no_damage_ticks()>10 && d.damage<=l.get_last_damage()){return Ok(())}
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
            // One event for plugins, of the kind that fits the source.
            let source = d.target_world.get_damage_source(d.entity_id);
            let (damager, behind, at) = source.map_or((V::Null, V::Null, V::Null), |s| (
                s.damager.map(|x| {
                    // Primed TNT has left the world when it hurts.
                    let known = row(Some(&d.target_world), x.id);
                    if known.is_null() { V::List(vals![uuid(x.uuid), x.id, x.entity_type.as_str(), world_name(&d.target_world), x.position.0, x.position.1, x.position.2, 0f32, 0f32, 0f64, 0f64, 0f64, false, true]) } else { known }
                }).into(),
                s.cause.map(uuid).into(),
                s.block.map(block).into(),
            ));
            if let Some(r) = ask("damage", vec![victim, cause.into(), d.damage.into(), damager, behind, at, world_name(&d.target_world).into()]) {
                d.cancelled |= r.at(0).bool();
                d.damage = r.at(1).num() as f32;
            }
            e.set_entity_damage(d)?;
        }
        18 => {
            let mut d = e.get_player_death()?;
            let said = d.death_message.to_json();
            if let Some(r) = ask("death", vec![id(&d.player), said.as_str().into(), d.dropped_exp.into(), d.keep_inventory.into()]) {
                d.cancelled |= r.at(0).bool();
                // False: unchanged, given again since the server does not take back the text it handed out.
                d.death_message = match r.at(1) { V::Bool(false) => text(&said), V::Null => text("\"\""), t => text(t.str()) };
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
            if let Some(r) = ask("click", vec![id(&d.player), kind.into(), i32::from(d.raw_slot).into(), d.hotbar_button.into(), crate::ops::menu(&uuid(d.player.get_id())), crate::ops::item(d.cursor.take())]) { d.cancelled |= r.bool(); }
            e.set_inventory_click(d)?;
        }
        21 => {
            let d = e.get_inventory_close()?;
            let who = uuid(d.player.get_id());
            let content = crate::ops::menu(&who);
            if state().menus.lock().unwrap().remove(&who).is_some() { ask("close", vals![who, content]); }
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
        30 => {
            let mut d = e.get_player_exp_change()?;
            if let Some(r) = ask("player-exp-change", vals![id(&d.player), d.amount]).filter(|r| !r.list().is_empty()) {
                d.amount = r.at(1).int() as i32;
                e.set_player_exp_change(d)?;
            }
        }
        158 => {
            let mut d = e.get_trade_select()?;
            if let Some(r) = ask("trade-select", vals![id(&d.player), i32::from(d.slot_index)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_trade_select(d)?;
            }
        }
        31 => {
            let mut d = e.get_player_item_held()?;
            if let Some(r) = ask("player-item-held", vals![id(&d.player), i32::from(d.previous_slot), i32::from(d.new_slot)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_item_held(d)?;
            }
        }
        32 => {
            let d = e.get_player_changed_main_hand()?;
            ask("player-changed-main-hand", vals![id(&d.player), key(d.main_hand)]);
        }
        33 => {
            let mut d = e.get_player_gamemode_change()?;
            if let Some(r) = ask("player-gamemode-change", vals![id(&d.player), key(d.previous_gamemode), key(d.new_gamemode)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_gamemode_change(d)?;
            }
        }
        34 => {
            let mut d = e.get_player_fish()?;
            if let Some(r) = ask("player-fish", vals![id(&d.player), d.caught_uuid.map(uuid), d.caught_type.as_str(), uuid(d.hook_uuid), key(d.state), key(d.hand), d.exp_to_drop]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.exp_to_drop = r.at(1).int() as i32;
                e.set_player_fish(d)?;
            }
        }
        35 => {
            let mut d = e.get_player_interact_entity()?;
            if let Some(r) = ask("player-interact-entity", vals![id(&d.player), row(None,d.entity_id), key(d.action), d.sneaking]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_interact_entity(d)?;
            }
        }
        36 => {
            let mut d = e.get_player_toggle_sneak()?;
            if let Some(r) = ask("player-toggle-sneak", vals![id(&d.player), d.is_sneaking]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_toggle_sneak(d)?;
            }
        }
        37 => {
            let mut d = e.get_player_toggle_flight()?;
            if let Some(r) = ask("player-toggle-flight", vals![id(&d.player), d.is_flying]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_toggle_flight(d)?;
            }
        }
        38 => {
            let mut d = e.get_player_toggle_sprint()?;
            if let Some(r) = ask("player-toggle-sprint", vals![id(&d.player), d.is_sprinting]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_toggle_sprint(d)?;
            }
        }
        39 => {
            let mut d = e.get_block_redstone()?;
            if let Some(r) = ask("block-redstone", vals![world_name(&d.target_world), i32::from(d.state_id), block(d.block_pos), d.old_current, d.new_current]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.new_current = r.at(1).int() as i32;
                e.set_block_redstone(d)?;
            }
        }
        40 => {
            let mut d = e.get_block_burn()?;
            if let Some(r) = ask("block-burn", vals![d.igniting_block.as_str(), d.block.as_str(), block(d.block_pos), world_name(&d.target_world)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_burn(d)?;
            }
        }
        41 => {
            let mut d = e.get_block_grow()?;
            if let Some(r) = ask("block-grow", vals![world_name(&d.target_world), d.old_block.as_str(), i32::from(d.old_state_id), d.new_block.as_str(), state_name(d.new_state_id), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.new_state_id = ops::parse_state(r.at(1).str()).unwrap_or(d.new_state_id);
                e.set_block_grow(d)?;
            }
        }
        42 => {
            let mut d = e.get_server_list_ping()?;
            if let Some(r) = ask("server-list-ping", vals![d.hostname.as_str(), d.address.host.as_str(), d.motd.to_json(), d.max_players, d.num_players, d.favicon.as_deref(), d.sample.iter().map(|n| n.as_str().into()).collect::<Vec<V>>()]).filter(|r| !r.list().is_empty()) {
                d.motd = text(r.at(1).str()); d.max_players = r.at(2).int() as u32; d.num_players = r.at(3).int() as u32;
                d.favicon = (!r.at(4).is_null()).then(|| r.at(4).str().to_owned());
                d.sample = r.at(5).list().iter().map(|n| n.str().to_owned()).collect();
                e.set_server_list_ping(d)?;
            }
        }
        43 => {
            let mut d = e.get_chunk_load()?;
            if let Some(r) = ask("chunk-load", vals![world_name(&d.target_world), d.chunk_x, d.chunk_z]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_chunk_load(d)?;
            }
        }
        44 => {
            let mut d = e.get_entity_death()?;
            if let Some(r) = ask("entity-death", vals![row(None,d.entity_id), d.dropped_exp]).filter(|r| !r.list().is_empty()) {
                d.dropped_exp = r.at(1).int() as i32;
                e.set_entity_death(d)?;
            }
        }
        45 => {
            let mut d = e.get_entity_spawn()?;
            if let Some(r) = ask("entity-spawn", vals![row(Some(&d.target_world),d.entity_id), d.entity_type.as_str(), point(d.position), world_name(&d.target_world)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_spawn(d)?;
            }
        }
        46 => {
            let mut d = e.get_creature_spawn()?;
            if let Some(r) = ask("creature-spawn", vals![row(Some(&d.target_world),d.entity_id), d.entity_type.as_str(), point(d.position), world_name(&d.target_world), d.spawn_reason.as_str(), d.player.as_ref().map(id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_creature_spawn(d)?;
            }
        }
        47 => {
            let mut d = e.get_entity_combust()?;
            if let Some(r) = ask("entity-combust", vals![row(None,d.entity_id), d.duration_secs]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.duration_secs = r.at(1).num() as f32;
                e.set_entity_combust(d)?;
            }
        }
        48 => {
            let mut d = e.get_entity_explode()?;
            if let Some(r) = ask("entity-explode", vals![world_name(&d.target_world), row(Some(&d.target_world),d.entity_id), point(d.position), d.yield_rate, d.affected_blocks.iter().copied().map(block).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.yield_rate = r.at(1).num() as f32; d.affected_blocks = r.at(2).list().iter().map(read_block).collect();
                e.set_entity_explode(d)?;
            }
        }
        49 => {
            let mut d = e.get_entity_pickup_item()?;
            if let Some(r) = ask("entity-pickup-item", vals![row(None,d.entity_id), d.item_name.as_str(), i32::from(d.count)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_pickup_item(&d)?;
            }
        }
        50 => {
            let mut d = e.get_entity_target()?;
            if let Some(r) = ask("entity-target", vals![row(None,d.entity_id), d.target_id.map(|v|row(None,v)), key(d.reason)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.target_id = (!r.at(1).is_null()).then(||r.at(1).int() as i32);
                e.set_entity_target(d)?;
            }
        }
        51 => {
            let mut d = e.get_entity_teleport()?;
            if let Some(r) = ask("entity-teleport", vals![row(None,d.entity_id), point(d.from_position), point(d.to_position)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.to_position = xyz(r.at(1));
                e.set_entity_teleport(d)?;
            }
        }
        52 => {
            let mut d = e.get_player_item_consume()?;
            if let Some(r) = ask("player-item-consume", vals![id(&d.player), d.item_name.as_str(), d.off_hand]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.item_name = r.at(1).str().into();
                e.set_player_item_consume(d)?;
            }
        }
        53 => {
            let mut d = e.get_player_drop_item()?;
            if let Some(r) = ask("player-drop-item", vals![id(&d.player), d.item_name.as_str(), i32::from(d.count)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_drop_item(d)?;
            }
        }
        54 => {
            let mut d = e.get_player_bed_enter()?;
            if let Some(r) = ask("player-bed-enter", vals![id(&d.player), block(d.bed_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_bed_enter(d)?;
            }
        }
        55 => {
            let d = e.get_player_bed_leave()?;
            ask("player-bed-leave", vals![id(&d.player), block(d.bed_pos)]);
        }
        56 => {
            let mut d = e.get_player_bucket_empty()?;
            if let Some(r) = ask("player-bucket-empty", vals![world_name(&d.target_world), id(&d.player), block(d.block_pos), d.bucket.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_bucket_empty(d)?;
            }
        }
        57 => {
            let mut d = e.get_player_bucket_fill()?;
            if let Some(r) = ask("player-bucket-fill", vals![world_name(&d.target_world), id(&d.player), block(d.block_pos), d.bucket.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_bucket_fill(d)?;
            }
        }
        58 => {
            let mut d = e.get_block_damage()?;
            if let Some(r) = ask("block-damage", vals![id(&d.player), block(d.block_pos), d.insta_break]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.insta_break = r.at(1).bool();
                e.set_block_damage(d)?;
            }
        }
        59 => {
            let mut d = e.get_block_ignite()?;
            if let Some(r) = ask("block-ignite", vals![block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_ignite(d)?;
            }
        }
        60 => {
            let mut d = e.get_block_from_to()?;
            if let Some(r) = ask("block-from-to", vals![world_name(&d.target_world), block(d.from_pos), block(d.to_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_from_to(d)?;
            }
        }
        61 => {
            let mut d = e.get_block_form()?;
            if let Some(r) = ask("block-form", vals![world_name(&d.target_world), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_form(d)?;
            }
        }
        62 => {
            let mut d = e.get_block_fade()?;
            if let Some(r) = ask("block-fade", vals![world_name(&d.target_world), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_fade(d)?;
            }
        }
        63 => {
            let mut d = e.get_block_dispense()?;
            if let Some(r) = ask("block-dispense", vals![block(d.block_pos), d.item_name.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.item_name = r.at(1).str().into();
                e.set_block_dispense(&d)?;
            }
        }
        64 => {
            let mut d = e.get_block_explode()?;
            if let Some(r) = ask("block-explode", vals![world_name(&d.target_world), block(d.block_pos), d.yield_rate, d.affected_blocks.iter().copied().map(block).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.yield_rate = r.at(1).num() as f32; d.affected_blocks = r.at(2).list().iter().map(read_block).collect();
                e.set_block_explode(d)?;
            }
        }
        65 => {
            let mut d = e.get_block_physics()?;
            if let Some(r) = ask("block-physics", vals![world_name(&d.target_world), block(d.block_pos), block(d.changed_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_physics(d)?;
            }
        }
        66 => {
            let mut d = e.get_block_piston_extend()?;
            if let Some(r) = ask("block-piston-extend", vals![world_name(&d.target_world), block(d.block_pos), d.direction.as_str(), d.blocks.iter().copied().map(block).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_piston_extend(d)?;
            }
        }
        67 => {
            let mut d = e.get_block_piston_retract()?;
            if let Some(r) = ask("block-piston-retract", vals![world_name(&d.target_world), block(d.block_pos), d.direction.as_str(), d.blocks.iter().copied().map(block).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_piston_retract(d)?;
            }
        }
        68 => {
            let mut d = e.get_sign_change()?;
            if let Some(r) = ask("sign-change", vals![world_name(&d.target_world), id(&d.player), block(d.block_pos), d.lines.iter().cloned().map(V::from).collect::<Vec<_>>(), d.is_front_text]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.lines = r.at(1).list().iter().map(|v|v.str().to_owned()).collect();
                e.set_sign_change(d)?;
            }
        }
        69 => {
            let mut d = e.get_weather_change()?;
            if let Some(r) = ask("weather-change", vals![world_name(&d.target_world), d.to_weather_state]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_weather_change(d)?;
            }
        }
        70 => {
            let mut d = e.get_thunder_change()?;
            if let Some(r) = ask("thunder-change", vals![world_name(&d.target_world), d.to_thunder_state]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_thunder_change(d)?;
            }
        }
        71 => {
            let d = e.get_world_load()?;
            ask("world-load", vals![world_name(&d.target_world)]);
        }
        72 => {
            let mut d = e.get_world_unload()?;
            if let Some(r) = ask("world-unload", vals![world_name(&d.target_world)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_world_unload(d)?;
            }
        }
        73 => {
            let mut d = e.get_chunk_populate()?;
            if let Some(r) = ask("chunk-populate", vals![d.chunk_x, d.chunk_z]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_chunk_populate(d)?;
            }
        }
        74 => {
            let mut d = e.get_chunk_unload()?;
            if let Some(r) = ask("chunk-unload", vals![d.chunk_x, d.chunk_z]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_chunk_unload(d)?;
            }
        }
        75 => {
            let d = e.get_world_init()?;
            ask("world-init", vals![world_name(&d.target_world)]);
        }
        76 => {
            let mut d = e.get_world_save()?;
            if let Some(r) = ask("world-save", vals![d.world_name.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_world_save(&d)?;
            }
        }
        77 => {
            let mut d = e.get_craft_item()?;
            if let Some(r) = ask("craft-item", vals![id(&d.player), d.recipe_id.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_craft_item(d)?;
            }
        }
        78 => {
            let mut d = e.get_furnace_smelt()?;
            if let Some(r) = ask("furnace-smelt", vals![block(d.block_pos), d.source_item.as_str(), d.result_item.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.result_item = r.at(1).str().into();
                e.set_furnace_smelt(&d)?;
            }
        }
        79 => {
            let mut d = e.get_furnace_burn()?;
            if let Some(r) = ask("furnace-burn", vals![block(d.block_pos), d.fuel_item.as_str(), d.burn_time]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.burn_time = r.at(1).int() as u32;
                e.set_furnace_burn(&d)?;
            }
        }
        80 => {
            let mut d = e.get_furnace_extract()?;
            if let Some(r) = ask("furnace-extract", vals![id(&d.player), block(d.block_pos), d.item_id.as_str(), d.item_amount, d.exp_gained]).filter(|r| !r.list().is_empty()) {
                d.exp_gained = r.at(1).num() as f32;
                e.set_furnace_extract(d)?;
            }
        }
        81 => {
            let mut d = e.get_vehicle_create()?;
            if let Some(r) = ask("vehicle-create", vals![row(None,d.vehicle_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_create(d)?;
            }
        }
        82 => {
            let mut d = e.get_vehicle_damage()?;
            if let Some(r) = ask("vehicle-damage", vals![row(None,d.vehicle_id), d.damage, d.attacker_id.map(|v|row(None,v))]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.damage = r.at(1).num() as f32;
                e.set_vehicle_damage(d)?;
            }
        }
        83 => {
            let mut d = e.get_vehicle_destroy()?;
            if let Some(r) = ask("vehicle-destroy", vals![row(None,d.vehicle_id), d.attacker_id.map(|v|row(None,v))]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_destroy(d)?;
            }
        }
        84 => {
            let mut d = e.get_vehicle_enter()?;
            if let Some(r) = ask("vehicle-enter", vals![row(None,d.vehicle_id), row(None,d.entered_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_enter(d)?;
            }
        }
        85 => {
            let mut d = e.get_vehicle_exit()?;
            if let Some(r) = ask("vehicle-exit", vals![row(None,d.vehicle_id), row(None,d.exited_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_exit(d)?;
            }
        }
        86 => {
            let mut d = e.get_vehicle_move()?;
            if let Some(r) = ask("vehicle-move", vals![row(None,d.vehicle_id), point(d.from_position), point(d.to_position)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_move(d)?;
            }
        }
        87 => {
            let mut d = e.get_vehicle_update()?;
            if let Some(r) = ask("vehicle-update", vals![row(None,d.vehicle_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_update(d)?;
            }
        }
        88 => {
            let mut d = e.get_prepare_item_enchant()?;
            if let Some(r) = ask("prepare-item-enchant", vals![id(&d.player), ops::item(Some(d.item.clone())), d.offers.iter().map(|o|V::List(vals![o.cost,o.enchantment_id,o.enchantment_level])).collect::<Vec<_>>(), d.bookshelf_count]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_prepare_item_enchant(d)?;
            }
        }
        89 => {
            let mut d = e.get_enchant_item()?;
            if let Some(r) = ask("enchant-item", vals![id(&d.player), ops::item(Some(d.item.clone())), d.option, d.cost, d.enchantments_to_add.iter().map(|o|V::List(vals![key(o.enchantment),o.level])).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.cost = r.at(1).int() as i32;
                e.set_enchant_item(d)?;
            }
        }
        90 => {
            let mut d = e.get_leaves_decay()?;
            if let Some(r) = ask("leaves-decay", vals![block(d.block_pos), world_name(&d.target_world)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_leaves_decay(d)?;
            }
        }
        91 => {
            let mut d = e.get_entity_change_block()?;
            if let Some(r) = ask("entity-change-block", vals![row(None,d.entity_id), block(d.block_pos), d.new_block.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.new_block = r.at(1).str().into();
                e.set_entity_change_block(&d)?;
            }
        }
        93 => {
            let mut d = e.get_entity_drop_item()?;
            if let Some(r) = ask("entity-drop-item", vals![row(None,d.entity_id), d.item_name.as_str(), i32::from(d.count)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_drop_item(&d)?;
            }
        }
        94 => {
            let mut d = e.get_entity_target_living_entity()?;
            if let Some(r) = ask("entity-target-living-entity", vals![row(None,d.entity_id), d.target_id.map(|v|row(None,v)), d.reason.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.target_id = (!r.at(1).is_null()).then(||r.at(1).int() as i32);
                e.set_entity_target_living_entity(&d)?;
            }
        }
        95 => {
            let mut d = e.get_projectile_hit()?;
            if let Some(r) = ask("projectile-hit", vals![row(None,d.entity_id), point(d.hit_position), d.hit_entity_id.map(|v|row(None,v))]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_projectile_hit(d)?;
            }
        }
        97 => {
            let mut d = e.get_async_player_pre_login()?;
            if let Some(r) = ask("async-player-pre-login", vals![d.player_name.as_str(), d.player_uuid.as_str(), d.ip_address.as_str(), d.kick_message.to_json(), d.connection_id as i64, d.server_address.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.kick_message = text(r.at(1).str());
                // A plugin answers for this player: another name and account, without asking the client to prove them.
                if r.list().len() > 2 && !r.at(3).is_null() {
                    d.verified_name = Some(r.at(2).str().into()); d.verified_uuid = Some(r.at(3).str().into());
                    let skin = |i| Some(r.at(i)).filter(|t| !t.is_null()).map(|t| t.str().into());
                    (d.textures, d.textures_signature) = (skin(4), skin(5));
                }
                e.set_async_player_pre_login(d)?;
            }
        }
        98 => {
            let mut d = e.get_player_advancement_done()?;
            if let Some(r) = ask("player-advancement-done", vals![id(&d.player), d.advancement_id.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_advancement_done(d)?;
            }
        }
        99 => {
            let mut d = e.get_player_changed_world()?;
            if let Some(r) = ask("player-changed-world", vals![id(&d.player), world_name(&d.from_world), world_name(&d.to_world)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_changed_world(d)?;
            }
        }
        100 => {
            let mut d = e.get_player_kick()?;
            if let Some(r) = ask("player-kick", vals![id(&d.player), d.reason.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.reason = r.at(1).str().into();
                e.set_player_kick(d)?;
            }
        }
        101 => {
            let d = e.get_player_level_change()?;
            ask("player-level-change", vals![id(&d.player), d.old_level, d.new_level]);
        }
        102 => {
            let mut d = e.get_player_statistic_increment()?;
            if let Some(r) = ask("player-statistic-increment", vals![id(&d.player), d.statistic_id.as_str(), d.amount]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_statistic_increment(d)?;
            }
        }
        103 => {
            let mut d = e.get_player_swap_hands()?;
            if let Some(r) = ask("player-swap-hands", vals![id(&d.player)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_swap_hands(d)?;
            }
        }
        104 => {
            let mut d = e.get_player_velocity()?;
            if let Some(r) = ask("player-velocity", vals![id(&d.player), point(d.velocity)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.velocity = xyz(r.at(1));
                e.set_player_velocity(d)?;
            }
        }
        106 => {
            let mut d = e.get_entity_regain_health()?;
            if let Some(r) = ask("entity-regain-health", vals![row(None,d.entity_id), d.amount]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.amount = r.at(1).num() as f32;
                e.set_entity_regain_health(d)?;
            }
        }
        107 => {
            let mut d = e.get_entity_air_change()?;
            if let Some(r) = ask("entity-air-change", vals![row(None,d.entity_id), d.amount]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.amount = r.at(1).int() as i32;
                e.set_entity_air_change(d)?;
            }
        }
        108 => {
            let mut d = e.get_entity_mount()?;
            if let Some(r) = ask("entity-mount", vals![row(None,d.entity_id), row(None,d.mounted_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_mount(d)?;
            }
        }
        109 => {
            let mut d = e.get_entity_dismount()?;
            if let Some(r) = ask("entity-dismount", vals![row(None,d.entity_id), row(None,d.dismounted_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_dismount(d)?;
            }
        }
        110 => {
            let mut d = e.get_entity_toggle_glide()?;
            if let Some(r) = ask("entity-toggle-glide", vals![row(None,d.entity_id), d.is_gliding]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_toggle_glide(d)?;
            }
        }
        111 => {
            let mut d = e.get_entity_toggle_swim()?;
            if let Some(r) = ask("entity-toggle-swim", vals![row(None,d.entity_id), d.is_swimming]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_toggle_swim(d)?;
            }
        }
        112 => {
            let mut d = e.get_player_item_damage()?;
            if let Some(r) = ask("player-item-damage", vals![id(&d.player), d.item_name.as_str(), d.damage]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.damage = r.at(1).int() as i32;
                e.set_player_item_damage(d)?;
            }
        }
        113 => {
            let mut d = e.get_entity_breed()?;
            if let Some(r) = ask("entity-breed", vals![row(None,d.father_id), row(None,d.mother_id), row(None,d.child_id), d.experience]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.experience = r.at(1).int() as i32;
                e.set_entity_breed(d)?;
            }
        }
        114 => {
            let mut d = e.get_entity_tame()?;
            if let Some(r) = ask("entity-tame", vals![row(None,d.entity_id), id(&d.owner)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_tame(d)?;
            }
        }
        115 => {
            let mut d = e.get_explosion_prime()?;
            if let Some(r) = ask("explosion-prime", vals![row(None,d.entity_id), d.radius, d.fire]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.radius = r.at(1).num() as f32; d.fire = r.at(2).bool();
                e.set_explosion_prime(d)?;
            }
        }
        116 => {
            let mut d = e.get_item_despawn()?;
            if let Some(r) = ask("item-despawn", vals![row(None,d.entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_item_despawn(d)?;
            }
        }
        117 => {
            let mut d = e.get_item_merge()?;
            if let Some(r) = ask("item-merge", vals![row(None,d.entity_id), row(None,d.target_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_item_merge(d)?;
            }
        }
        118 => {
            let d = e.get_player_item_break()?;
            ask("player-item-break", vals![id(&d.player), d.item_name.as_str()]);
        }
        119 => {
            let mut d = e.get_block_spread()?;
            if let Some(r) = ask("block-spread", vals![block(d.source_pos), block(d.target_pos), world_name(&d.target_world), state_name(d.new_state_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.new_state_id = ops::parse_state(r.at(1).str()).unwrap_or(d.new_state_id);
                e.set_block_spread(d)?;
            }
        }
        120 => {
            let mut d = e.get_player_pre_login()?;
            if let Some(r) = ask("player-pre-login", vals![d.player_name.as_str(), d.player_uuid.as_str(), d.ip_address.as_str(), d.kick_message.to_json()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.kick_message = text(r.at(1).str());
                e.set_player_pre_login(d)?;
            }
        }
        121 => {
            let mut d = e.get_player_interact_at_entity()?;
            if let Some(r) = ask("player-interact-at-entity", vals![id(&d.player), row(None,d.entity_id), d.clicked_x, d.clicked_y, d.clicked_z, i32::from(d.hand)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_interact_at_entity(d)?;
            }
        }
        122 => {
            let mut d = e.get_player_egg_throw()?;
            if let Some(r) = ask("player-egg-throw", vals![id(&d.player), uuid(d.egg_uuid), d.hatching, i32::from(d.num_hatches), d.hatching_type.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.hatching = r.at(1).bool(); d.num_hatches = r.at(2).int() as u8; d.hatching_type = r.at(3).str().into();
                e.set_player_egg_throw(d)?;
            }
        }
        123 => {
            let mut d = e.get_player_animation()?;
            if let Some(r) = ask("player-animation", vals![id(&d.player), d.animation_type.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_animation(d)?;
            }
        }
        190 => { let d = e.get_player_custom_payload()?; ask("payload", vec![id(&d.player), d.channel.as_str().into(), V::Bytes(d.data)]); }
        124 => {
            let mut d = e.get_player_locale_change()?;
            if let Some(r) = ask("player-locale-change", vals![id(&d.player), d.new_locale.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_locale_change(d)?;
            }
        }
        191 => { let d = e.get_player_resource_pack_status()?; ask("player-resource-pack-status", vals![id(&d.player), d.pack_id.as_str(), d.status.as_str()]); }
        125 => {
            let mut d = e.get_entity_break_door()?;
            if let Some(r) = ask("entity-break-door", vals![row(None,d.entity_id), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_break_door(d)?;
            }
        }
        126 => {
            let mut d = e.get_entity_interact()?;
            if let Some(r) = ask("entity-interact", vals![row(None,d.entity_id), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_interact(d)?;
            }
        }
        127 => {
            let mut d = e.get_entity_enter_block()?;
            if let Some(r) = ask("entity-enter-block", vals![row(None,d.entity_id), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_enter_block(d)?;
            }
        }
        128 => {
            let mut d = e.get_entity_combust_by_entity()?;
            if let Some(r) = ask("entity-combust-by-entity", vals![row(None,d.entity_id), row(None,d.combuster_id), d.duration]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.duration = r.at(1).num() as f32;
                e.set_entity_combust_by_entity(d)?;
            }
        }
        129 => {
            let mut d = e.get_entity_combust_by_block()?;
            if let Some(r) = ask("entity-combust-by-block", vals![row(None,d.entity_id), block(d.combuster), d.duration]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.duration = r.at(1).num() as f32;
                e.set_entity_combust_by_block(d)?;
            }
        }
        130 => {
            let mut d = e.get_firework_explode()?;
            if let Some(r) = ask("firework-explode", vals![row(None,d.entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_firework_explode(d)?;
            }
        }
        131 => {
            let mut d = e.get_entity_remove()?;
            if let Some(r) = ask("entity-remove", vals![row(None,d.entity_id), d.cause.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_remove(&d)?;
            }
        }
        132 => {
            let mut d = e.get_entity_resurrect()?;
            if let Some(r) = ask("entity-resurrect", vals![row(None,d.entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entity_resurrect(d)?;
            }
        }
        133 => {
            let mut d = e.get_sheep_regrow_wool()?;
            if let Some(r) = ask("sheep-regrow-wool", vals![row(None,d.entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_sheep_regrow_wool(d)?;
            }
        }
        134 => {
            let mut d = e.get_slime_split()?;
            if let Some(r) = ask("slime-split", vals![row(None,d.entity_id), d.count]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.count = r.at(1).int() as i32;
                e.set_slime_split(d)?;
            }
        }
        135 if !ops::FOOD_SET.load(std::sync::atomic::Ordering::Relaxed) => {
            let mut d = e.get_food_level_change()?;
            if let Some(r) = ask("food-level-change", vals![row(None,d.entity_id), i32::from(d.food_level)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.food_level = r.at(1).int() as u8;
                e.set_food_level_change(d)?;
            }
        }
        136 => {
            let mut d = e.get_block_exp()?;
            if let Some(r) = ask("block-exp", vals![block(d.block_pos), world_name(&d.target_world), d.exp]).filter(|r| !r.list().is_empty()) {
                d.exp = r.at(1).int() as i32;
                e.set_block_exp(d)?;
            }
        }
        137 => {
            let d = e.get_block_damage_abort()?;
            ask("block-damage-abort", vals![id(&d.player), block(d.block_pos), world_name(&d.target_world), ops::item(Some(d.item_in_hand.clone()))]);
        }
        138 => {
            let mut d = e.get_time_skip()?;
            if let Some(r) = ask("time-skip", vals![d.skip_amount]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.skip_amount = r.at(1).int() as i64;
                e.set_time_skip(d)?;
            }
        }
        139 => {
            let mut d = e.get_player_recipe_discover()?;
            if let Some(r) = ask("player-recipe-discover", vals![id(&d.player), d.recipe_id.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_recipe_discover(d)?;
            }
        }
        140 => {
            let mut d = e.get_player_harvest_block()?;
            if let Some(r) = ask("player-harvest-block", vals![id(&d.player), block(d.block_pos), d.harvested_items.iter().map(|s|s.clone()).map(|s|ops::item(Some(s))).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_harvest_block(d)?;
            }
        }
        141 => {
            let mut d = e.get_player_shear_entity()?;
            if let Some(r) = ask("player-shear-entity", vals![id(&d.player), row(None,d.entity_id), i32::from(d.hand)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_shear_entity(d)?;
            }
        }
        142 => {
            let mut d = e.get_player_leash_entity()?;
            if let Some(r) = ask("player-leash-entity", vals![id(&d.player), row(None,d.entity_id), row(None,d.holder_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_leash_entity(d)?;
            }
        }
        143 => {
            let mut d = e.get_player_unleash_entity()?;
            if let Some(r) = ask("player-unleash-entity", vals![id(&d.player), row(None,d.entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_unleash_entity(d)?;
            }
        }
        144 => {
            let mut d = e.get_player_register_channel()?;
            if let Some(r) = ask("player-register-channel", vals![id(&d.player), d.channel.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_register_channel(d)?;
            }
        }
        145 => {
            let mut d = e.get_player_unregister_channel()?;
            if let Some(r) = ask("player-unregister-channel", vals![id(&d.player), d.channel.as_str()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_player_unregister_channel(d)?;
            }
        }
        146 => {
            let mut d = e.get_vehicle_block_collision()?;
            if let Some(r) = ask("vehicle-block-collision", vals![row(None,d.vehicle_id), block(d.block_pos)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_block_collision(d)?;
            }
        }
        147 => {
            let mut d = e.get_vehicle_entity_collision()?;
            if let Some(r) = ask("vehicle-entity-collision", vals![row(None,d.vehicle_id), row(None,d.collided_entity_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_vehicle_entity_collision(d)?;
            }
        }
        148 => {
            // The server has no event of its own when a player leaves by a portal: a change of world from inside one.
            let mut d = e.get_player_change_world()?;
            let at = d.player.get_position();
            let inside = d.previous_world.get_block_state(BlockPos { x: at.0.floor() as i32, y: at.1.floor() as i32, z: at.2.floor() as i32 }).block_name;
            let cause = match inside.trim_start_matches("minecraft:") { "nether_portal" => "NETHER_PORTAL", "end_portal" => "END_PORTAL", _ => return Ok(()) };
            let args = vals![id(&d.player), place(&d.previous_world, at, d.player.get_yaw(), d.player.get_pitch()), place(&d.new_world, d.position, d.yaw, d.pitch), cause];
            if let Some(r) = ask("player-portal", args).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                if !r.at(1).is_null() {
                    if let Ok(w) = ops::new_world(r.at(1).at(0).str()) { d.new_world = w; }
                    d.position = pos(r.at(1));
                    d.yaw = r.at(1).at(4).num() as f32;
                    d.pitch = r.at(1).at(5).num() as f32;
                }
                e.set_player_change_world(d)?;
            }
        }
        150 => {
            let mut d = e.get_player_login()?;
            let who = uuid(d.player.get_id());
            state().players.lock().unwrap().insert(who.clone(), Arc::new(e.get_player_login()?.player));
            let answer = ask("player-login", vals![crate::ops::player_info(&d.player), d.kick_message.to_json()]).filter(|r| !r.list().is_empty());
            state().players.lock().unwrap().remove(&who);
            if let Some(r) = answer {
                d.cancelled |= r.at(0).bool(); d.kick_message = text(r.at(1).str());
                e.set_player_login(d)?;
            }
        }
        151 => {
            let d = e.get_server_load()?;
            // Some plugins do all their work here; the server is not open yet.
            crate::LOADING.store(true, Ordering::Relaxed);
            if let Some(l) = crate::link() { l.call("event", &["server-load".into(), V::List(vals![key(d.load_type)])], Duration::from_secs(120)); }
            crate::LOADING.store(false, Ordering::Relaxed);
        }
        152 => {
            let d = e.get_spawn_change()?;
            ask("spawn-change", vals![world_name(&d.target_world), block(d.previous_position), d.previous_yaw, d.previous_pitch, block(d.new_position), d.new_yaw, d.new_pitch]);
        }
        153 => {
            let mut d = e.get_entity_block_form()?;
            if let Some(r) = ask("entity-block-form", vals![row(Some(&d.target_world),d.entity_id), block(d.block_pos), world_name(&d.target_world), state_name(d.new_state_id)]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.new_state_id = ops::parse_state(r.at(1).str()).unwrap_or(d.new_state_id);
                e.set_entity_block_form(d)?;
            }
        }
        154 => {
            let mut d = e.get_entity_exhaustion()?;
            if let Some(r) = ask("entity-exhaustion", vals![row(None,d.entity_id), d.exhaustion]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool(); d.exhaustion = r.at(1).num() as f32;
                e.set_entity_exhaustion(d)?;
            }
        }
        155 => {
            let mut d = e.get_entities_load()?;
            if let Some(r) = ask("entities-load", vals![d.chunk_x, d.chunk_z, d.entity_count]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entities_load(d)?;
            }
        }
        156 => {
            let mut d = e.get_entities_unload()?;
            if let Some(r) = ask("entities-unload", vals![d.chunk_x, d.chunk_z, d.entity_count]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_entities_unload(d)?;
            }
        }
        157 => {
            let mut d = e.get_block_fertilize()?;
            if let Some(r) = ask("block-fertilize", vals![block(d.block_pos), world_name(&d.target_world), d.player.as_ref().map(id), d.changed_blocks.iter().map(|(p,s)|V::List(vals![block(*p),state_name(*s)])).collect::<Vec<_>>()]).filter(|r| !r.list().is_empty()) {
                d.cancelled |= r.at(0).bool();
                e.set_block_fertilize(d)?;
            }
        }
        _ => {}
    }
    Ok(())
}
