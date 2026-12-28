use super::*;
use crate::api::pumpkin::plugin::{
    block_entity::{BlockEntity, BlockEntityType},
    common::{NbtTag, NbtTree},
    game_rules::GameRuleValue,
    server::Dimension,
    world::{ExplosionInteraction, HeightmapType},
};
use entities::{key, rows};
use std::collections::HashMap;

fn xyz(v: &V) -> (f64, f64, f64) {
    (v.at(0).num(), v.at(1).num(), v.at(2).num())
}
fn point(p: (f64, f64, f64)) -> V {
    V::List(vals![p.0, p.1, p.2])
}

fn plain(e: BlockEntityType) -> BlockEntity {
    macro_rules! each { ($($n:ident)*) => { match e { $(BlockEntityType::$n(e) => e.get_block_entity(),)* } } }
    each!(CommandBlockEntity SignBlockEntity HangingSignBlockEntity JukeboxBlockEntity ChestBlockEntity TrappedChestBlockEntity MobSpawnerBlockEntity MapBlockEntity BannerBlockEntity BarrelBlockEntity BeaconBlockEntity BedBlockEntity BeehiveBlockEntity BellBlockEntity BlastingFurnaceBlockEntity BrewingStandBlockEntity BrushableBlockBlockEntity CalibratedSculkSensorBlockEntity CampfireBlockEntity ChiseledBookshelfBlockEntity ComparatorBlockEntity ConduitBlockEntity CopperGolemStatueBlockEntity CrafterBlockEntity CreakingHeartBlockEntity DaylightDetectorBlockEntity DecoratedPotBlockEntity DispenserBlockEntity DropperBlockEntity EnchantingTableBlockEntity EndGatewayBlockEntity EndPortalBlockEntity EnderChestBlockEntity FurnaceBlockEntity HopperBlockEntity JigsawBlockEntity LecternBlockEntity PistonBlockEntity PotentSulfurBlockEntity SculkCatalystBlockEntity SculkSensorBlockEntity SculkShriekerBlockEntity ShelfBlockEntity ShulkerBoxBlockEntity SkullBlockEntity SmokerBlockEntity StructureBlockBlockEntity TestBlockBlockEntity TestInstanceBlockBlockEntity TrialSpawnerBlockEntity VaultBlockEntity ContainerBlockEntity)
}

/// What the plugin side needs to know of a world.
pub fn row(w: &World) -> V {
    V::List(vals![world_name(w), uuid(w.get_uuid()), full(&w.get_dimension()), w.get_min_y(), w.get_max_y(), w.get_seed()])
}

/// Where the original server keeps a world made by a plugin, below the folder of the first one.
pub fn folder(name: &str) -> String { format!("dimensions/minecraft/{}", name.to_lowercase()) }

/// name, environment, seed, settings file or null: opens a world, or makes it when it does not exist.
pub fn create(a: &[V]) -> R {
    let name = a[0].str();
    let (dimension, inner) = match a[1].str() { "NETHER" => (Dimension::Nether, "DIM-1"), "THE_END" => (Dimension::End, "DIM1"), _ => (Dimension::Overworld, "") };
    let folder = folder(name);
    let dir = std::path::Path::new(first_world()).join(&folder);
    let fresh = !dir.exists();
    if dir.components().any(|c| !matches!(c, std::path::Component::Normal(_))) { return Err(format!("invalid world name {name}")); }
    prepare(&dir, &dir.join(inner), a[3].bytes()).map_err(|e| format!("{}: {e}", dir.display()))?;
    // A world of a plugin has its generator before its first chunk, those around the spawn being made at once.
    let own = a.get(4).filter(|g| !g.is_null()).and_then(|g| server().ok()?.create_world_with_chunk_generator(&folder, dimension, Some(a[2].int()), g.int() as u32).ok());
    let had = own.is_some();
    let w = match own { Some(w) => w, None => server()?.create_world_with_seed(&folder, dimension, Some(a[2].int())) };
    if !world_name(&w).eq_ignore_ascii_case(name) { return Err(format!("the server answered with world {} for {name}", world_name(&w))); }
    let mut row = row(&w);
    if let V::List(l) = &mut row { l[0] = name.into(); l.push(fresh.into()); l.push(had.into()); }
    Ok(row)
}

/// Gives the folder the layout of the original server: chunks at its top. This server keeps those of
/// another environment one folder deeper, so a copied world has them moved.
fn prepare(dir: &std::path::Path, chunks: &std::path::Path, settings: &[u8]) -> std::io::Result<()> {
    let new = !dir.exists();
    if !chunks.join("region").exists() {
        std::fs::create_dir_all(chunks)?;
        for x in ["region", "entities", "poi"] { if dir.join(x).exists() { std::fs::rename(dir.join(x), chunks.join(x))?; } }
        std::fs::create_dir_all(chunks.join("region"))?;
    }
    if new && !settings.is_empty() {
        std::fs::create_dir_all(dir.join("data/minecraft"))?;
        std::fs::write(dir.join("data/minecraft/world_gen_settings.dat"), settings)?;
    }
    Ok(())
}

fn snapshot(w: &World, c: &world::Chunk, biomes: bool, light: bool, tiles: bool) -> V {
    let mut palette = HashMap::new();
    let mut blocks: Vec<u8> = Vec::new();
    let mut names = Vec::new();
    let mut locations = Vec::new();
    let mut biome_data = Vec::new();
    let (min, max) = (w.get_min_y(), w.get_max_y());
    let mut ids = crate::blocks::ids(w, (c.get_x() * 16, min, c.get_z() * 16), (16, max - min, 16)).into_iter();
    let mut levels = if light { c.get_light_levels() } else { Vec::new() }.into_iter();
    for y in min..max {
        for z in 0..16 {
            for x in 0..16 {
                let p = BlockPos { x, y, z };
                let id = ids.next().unwrap_or(0);
                let (index, has_tile) = *palette.entry(id).or_insert_with(|| {
                    let s = c.get_block_state(p);
                    let index = names.len() as i32;
                    names.push(state_string(&s.block_name, &s.properties).into());
                    (index, s.block_entity_type != u16::MAX)
                });
                if tiles {
                    if has_tile && c.get_block_entity(p).is_some() {
                        locations.push(V::List(vals![x, y, z]));
                    }
                    continue;
                }
                let mut packed = index;
                if light {
                    let l = i32::from(levels.next().unwrap_or(0));
                    packed |= (l >> 4) << 16 | (l & 15) << 20;
                }
                blocks.extend_from_slice(&packed.to_le_bytes());
                if biomes && x % 4 == 0 && z % 4 == 0 && y % 4 == 0 {
                    biome_data.push(key(c.get_biome(p)).into());
                }
            }
        }
    }
    if tiles {
        V::List(locations)
    } else {
        V::List(vals![names, V::Bytes(blocks), biome_data, w.get_time_of_day() as i64])
    }
}
pub fn exec(op: &str, a: &[V]) -> R {
    let arg = |i: usize| a.get(i).unwrap_or(&V::Null);
    let w = world(arg(0).str())?;
    let (x, y, z) = (
        arg(1).int() as i32,
        arg(2).int() as i32,
        arg(3).int() as i32,
    );
    let p = BlockPos { x, y, z };
    let at = arg(1);
    let pos = || (at.at(1).num(), at.at(2).num(), at.at(3).num());
    let chunk = || {
        w.get_chunk(x, y)
            .or_else(|| crate::held::load(&w, x, y, true).then(|| w.get_chunk(x, y)).flatten())
            .ok_or("missing chunk")
    };
    Ok(match op {
        "entities" => rows(w.get_entities()),
        "near" => rows(w.get_entities_in_box(xyz(at), xyz(arg(2)))),
        "chunkentities" => rows(chunk()?.get_entities()),
        "summon" => {
            let Some(t) = entity_type(arg(2).str()) else {
                return Ok(V::Null);
            };
            let Some(id) = parse_uuid(arg(3).str()) else {
                return Ok(V::Null);
            };
            w.spawn_entity_with_uuid(t, pos(), id, at.at(4).num() as f32, at.at(5).num() as f32)
                .as_ref()
                .map(info)
                .into()
        }
        "drop" => {
            let Some(s) = stack(arg(2), None)? else {
                return Ok(V::Null);
            };
            info(&if arg(3).bool() {
                w.drop_item_naturally(pos(), s)
            } else {
                w.drop_item(pos(), s)
            })
        }
        "lightning" => {
            let (a, b, c) = pos();
            let nearby =
                || w.get_entities_in_box((a - 1., b - 1., c - 1.), (a + 1., b + 1., c + 1.));
            let before: Vec<_> = nearby().iter().map(|e| e.get_id()).collect();
            w.strike_lightning(pos(), arg(2).bool());
            nearby()
                .iter()
                .find(|e| !before.contains(&e.get_id()) && key(e.get_type()) == "lightning_bolt")
                .map(info)
                .into()
        }
        "explode" => {
            w.create_explosion(
                pos(),
                arg(2).num() as f32,
                arg(3).bool(),
                if arg(4).bool() {
                    ExplosionInteraction::Tnt
                } else {
                    ExplosionInteraction::None
                },
            );
            true.into()
        }
        "particles" => {
            if let Some(t) = particle(arg(2).str()) {
                w.spawn_particle_raw(
                    t,
                    arg(6).bool(),
                    pos(),
                    xyz(arg(3)),
                    arg(4).num() as f32,
                    arg(5).int() as i32,
                    &[],
                )
            }
            V::Null
        }
        "rayblock" => w
            .ray_trace_block(xyz(at), xyz(arg(2)), arg(3).bool())
            .map(|r| {
                V::List(vals![
                    point(r.hit_pos),
                    r.pos.x,
                    r.pos.y,
                    r.pos.z,
                    key(r.face)
                ])
            })
            .into(),
        "rayentities" => V::List(
            w.ray_trace_entities(xyz(at), xyz(arg(2)))
                .iter()
                .map(|r| V::List(vals![point(r.hit_pos), info(&r.entity)]))
                .collect(),
        ),
        "topmap" => w
            .get_heightmap_height(
                match arg(3).str() {
                    "WORLD_SURFACE" | "WORLD_SURFACE_WG" => HeightmapType::WorldSurface,
                    "MOTION_BLOCKING_NO_LEAVES" => HeightmapType::MotionBlockingNoLeaves,
                    _ => HeightmapType::MotionBlocking,
                },
                x,
                y,
            )
            .into(),
        "biome" => key(w.get_biome(p)).into(),
        "setbiome" => {
            if let Some(b) = biome(arg(4).str()) {
                w.set_biome(p, b)
            }
            V::Null
        }
        "sky" => i32::from(w.get_sky_light(p)).into(),
        "light" => i32::from(w.get_block_light(p)).into(),
        "sea" => w.get_sea_level().into(),
        "age" => w.get_world_age().into(),
        "setage" => {
            w.set_world_age(at.int());
            V::Null
        }
        "rainlength" => w.get_weather_duration().into(),
        "setrainlength" => {
            w.set_weather_duration(x);
            V::Null
        }
        "thunderlength" => w.get_thunder_duration().into(),
        "setthunderlength" => {
            w.set_thunder_duration(x);
            V::Null
        }
        "clearlength" => w.get_clear_weather_duration().into(),
        "setclearlength" => {
            w.set_clear_weather_duration(x);
            V::Null
        }
        "setdifficulty" => {
            w.set_difficulty(match at.str() {
                "PEACEFUL" => WorldDifficulty::Peaceful,
                "EASY" => WorldDifficulty::Easy,
                "HARD" => WorldDifficulty::Hard,
                _ => WorldDifficulty::Normal,
            });
            V::Null
        }
        "save" => {
            w.save()?;
            V::Null
        }
        "generated" => w.is_chunk_generated(x, y).into(),
        "forced" => crate::held::forced(&w, x, y).into(),
        "setforced" => {
            crate::held::force(&w, x, y, arg(3).bool());
            V::Null
        }
        "chunks" => V::List(
            w.get_loaded_chunks()
                .iter()
                .map(|c| V::List(vals![c.get_x(), c.get_z()]))
                .collect(),
        ),
        "forcedchunks" => V::List(
            w.get_force_loaded_chunks()
                .iter()
                .filter(|&&(x, z)| crate::held::forced(&w, x, z))
                .map(|&(x, z)| V::List(vals![x, z]))
                .collect(),
        ),
        // It may have been left since the plugin asked for it.
        "inhabited" => chunk().map_or(0, |c| c.get_inhabited_time()).into(),
        "setinhabited" => {
            chunk()?.set_inhabited_time(arg(3).int());
            V::Null
        }
        "snapshot" | "tiles" => {
            snapshot(&w, &chunk()?, arg(3).bool(), arg(4).bool(), op == "tiles")
        }
        "rule" | "setrule" => {
            let Some(rule) = game_rule(at.str()) else {
                return Ok(V::Null);
            };
            match w.get_game_rule(rule) {
                GameRuleValue::Int(v) => {
                    if op == "rule" {
                        return Ok(v.into());
                    }
                    w.set_game_rule(rule, GameRuleValue::Int(y))
                }
                GameRuleValue::Bool(v) => {
                    if op == "rule" {
                        return Ok(v.into());
                    }
                    w.set_game_rule(rule, GameRuleValue::Bool(arg(2).bool()))
                }
            }
            true.into()
        }
        // Data of plugins on a block, kept with it.
        "pdc" => w
            .get_block_entity(p)
            .and_then(|e| plain(e).get_custom_data("bukkit", "pdc"))
            .and_then(|t| match t.tags.get(t.root as usize) {
                Some(NbtTag::StringTag(s)) => Some(s.clone()),
                _ => None,
            })
            .into(),
        "setpdc" => {
            if let Some(e) = w.get_block_entity(p) {
                let e = plain(e);
                match arg(4) {
                    V::Null => e.remove_custom_data("bukkit", "pdc"),
                    v => e.set_custom_data("bukkit", "pdc", &NbtTree { root: 0, tags: vec![NbtTag::StringTag(v.str().into())] }),
                }
            }
            V::Null
        }
        "nbt" => w
            .get_block_entity_nbt(p)
            .map(|a| V::List(a.into_iter().map(|b| V::from(i32::from(b))).collect()))
            .into(),
        "setnbt" => w
            .set_block_entity_nbt(
                p,
                &arg(4)
                    .list()
                    .iter()
                    .map(|v| v.int() as u8)
                    .collect::<Vec<_>>(),
            )
            .is_ok()
            .into(),
        "contents" | "slot" | "setslot" | "setcontents" => {
            use BlockEntityType::*;
            let c = match w.get_block_entity(p) {
                Some(ChestBlockEntity(c)) => c.get_container(),
                Some(TrappedChestBlockEntity(c)) => c.get_container(),
                Some(BarrelBlockEntity(c)) => c.get_container(),
                Some(ShulkerBoxBlockEntity(c)) => c.get_container(),
                Some(HopperBlockEntity(c)) => c.get_container(),
                Some(FurnaceBlockEntity(c)) => c.get_container(),
                _ => return Ok(V::Null),
            };
            let slot = arg(4).int() as u32;
            match op {
                "contents" => V::List(
                    c.get_inventory()
                        .get_all_items()
                        .into_iter()
                        .map(try_item)
                        .collect::<Result<_,_>>()?,
                ),
                "setcontents" => {
                    for (i, v) in arg(4).list().iter().take(c.get_size() as usize).enumerate() {
                        let i = i as u32;
                        let s = c.get_stack(i);
                        if try_item(s.as_ref().map(|s| s.clone()))? != *v {
                            c.set_stack(i, stack(v, s)?)
                        }
                    }
                    V::Null
                }
                _ if slot >= c.get_size() => V::Null,
                "slot" => try_item(c.get_stack(slot))?,
                _ => {
                    c.set_stack(slot, stack(arg(5), c.get_stack(slot))?);
                    V::Null
                }
            }
        }
        _ => return Err(format!("unknown world operation {op}")),
    })
}
