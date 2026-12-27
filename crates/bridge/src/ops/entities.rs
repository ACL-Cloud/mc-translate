use super::*;
use std::sync::atomic::{AtomicBool, Ordering};
use crate::api::pumpkin::plugin::{
    attributes::{AttributeModifier, ModifierOperation},
    common::{NbtTag, NbtTree},
    status_effect::StatusEffectInstance,
    world::{Entity, EquipmentSlot},
};

/// Set while a plugin takes the last health away.
pub static KILLING: AtomicBool = AtomicBool::new(false);

/// Death without a damage event, whatever protects the entity, as when a plugin takes its health away.
pub fn kill(e: &Entity) {
    let Some(l) = e.as_living() else { return };
    if l.get_health() <= 0.0 { return; }
    KILLING.store(true, Ordering::Relaxed);
    l.set_no_damage_ticks(0);
    l.damage(f32::MAX, DamageType::Generic);
    if l.get_health() > 0.0 { l.damage(f32::MAX, DamageType::GenericKill); }
    KILLING.store(false, Ordering::Relaxed);
}

pub fn key(v: impl std::fmt::Debug) -> String {
    crate::snake(&format!("{v:?}"))
        .rsplit("::")
        .next()
        .unwrap()
        .to_owned()
}

pub fn info(e: &Entity) -> V {
    let p = e.get_position();
    let v = e.get_velocity();
    V::List(vals![
        uuid(e.get_uuid()),
        e.get_id(),
        key(e.get_type()),
        world_name(&e.get_world()),
        p.0,
        p.1,
        p.2,
        e.get_yaw(),
        e.get_pitch(),
        v.0,
        v.1,
        v.2,
        e.is_on_ground(),
        e.is_dead()
    ])
}
pub fn rows(list: Vec<Entity>) -> V {
    V::List(list.iter().map(info).collect())
}
fn find(id: &str) -> Option<Entity> {
    let u = parse_uuid(id)?;
    if let Some(p) = state().players.lock().unwrap().get(id).cloned() {
        return Some(p.as_entity());
    }
    server()
        .ok()?
        .get_all_worlds()
        .into_iter()
        .find_map(|w| w.get_entity_by_uuid(u))
}
fn equipment(s: &str) -> Option<EquipmentSlot> {
    use EquipmentSlot::*;
    Some(match s {
        "HAND" => MainHand,
        "OFF_HAND" => OffHand,
        "FEET" => Feet,
        "LEGS" => Legs,
        "CHEST" => Chest,
        "HEAD" => Head,
        "BODY" => Body,
        "SADDLE" => Saddle,
        _ => return None,
    })
}
pub fn exec(op: &str, a: &[V]) -> R {
    let arg = |i: usize| a.get(i).unwrap_or(&V::Null);
    let Some(e) = find(arg(0).str()) else {
        return Ok(V::Null);
    };
    let x = arg(1);
    let y = arg(2);
    let z = arg(3);
    let n = x.int() as i32;
    let f = x.num() as f32;
    let b = x.bool();
    let pos = || (x.num(), y.num(), z.num());
    let living = || e.as_living().ok_or("not living");
    let mob = || e.as_mob().ok_or("not a mob");
    let attr = || attribute(x.str()).ok_or("unknown attribute");
    Ok(match op {
        "info" => info(&e),
        "nbt" => V::Bytes(super::nbt::encode(&e.get_nbt())?),
        "merge" => {
            e.merge_nbt(&super::nbt::decode(x.bytes())?)?;
            V::Null
        }
        "tp" => {
            e.teleport_with_rotation(
                (x.at(1).num(), x.at(2).num(), x.at(3).num()),
                x.at(4).num() as f32,
                x.at(5).num() as f32,
                super::new_world(x.at(0).str())?,
            );
            return Ok(info(&e));
        }
        "rotation" => {
            e.set_rotation(f, y.num() as f32);
            V::Null
        }
        "setvel" => {
            e.set_velocity(pos());
            V::Null
        }
        "remove" => {
            e.remove();
            V::Null
        }
        "name" => e.get_name().to_json().into(),
        "custom" => e.get_custom_name().map(|t| t.to_json()).into(),
        "setcustom" => {
            if x.is_null() {
                e.clear_custom_name()
            } else {
                e.set_custom_name(text(x.str()))
            }
            V::Null
        }
        "tags" => V::List(e.get_scoreboard_tags().into_iter().map(V::from).collect()),
        "addtag" => e.add_scoreboard_tag(x.str()).into(),
        "deltag" => e.remove_scoreboard_tag(x.str()).into(),
        "box" => {
            let q = e.get_bounding_box();
            V::List(vals![q.min.0, q.min.1, q.min.2, q.max.0, q.max.1, q.max.2])
        }
        "near" => rows(e.get_nearby_entities(x.num(), y.num(), z.num())),
        "passengers" => rows(e.get_passengers()),
        "vehicle" => e.get_vehicle().as_ref().map(info).into(),
        "leave" => {
            let had = e.get_vehicle().is_some();
            if had {
                e.set_vehicle(None)
            }
            (had && e.get_vehicle().is_none()).into()
        }
        "eject" => {
            let had = !e.get_passengers().is_empty();
            if had {
                e.eject_passengers()
            }
            (had && e.get_passengers().is_empty()).into()
        }
        "mount" | "unmount" => {
            let Some(other) = find(x.str()) else {
                return Ok(false.into());
            };
            let has = || {
                e.get_passengers()
                    .iter()
                    .any(|p| uuid(p.get_uuid()) == x.str())
            };
            if has() == (op == "mount") || other.get_id() == e.get_id() {
                return Ok(false.into());
            }
            if op == "mount" {
                e.add_passenger(other)
            } else {
                e.remove_passenger(other)
            }
            (has() == (op == "mount")).into()
        }
        "item" => try_item(e.get_item_stack())?,
        "setitem" => stack(x, e.get_item_stack())?
            .is_some_and(|s| e.set_item_stack(s))
            .into(),
        "delay" => e.get_pickup_delay().into(),
        "setdelay" => e.set_pickup_delay(n.clamp(0, 255) as u8).into(),
        "damage" => {
            living()?.damage(f, DamageType::Generic);
            V::Null
        }
        "heal" => {
            living()?.heal(f);
            V::Null
        }
        "base" => living()?.get_attribute_base(attr()?).into(),
        "value" => living()?.get_attribute_value(attr()?).into(),
        "setbase" => {
            living()?.set_attribute_base(attr()?, y.num());
            V::Null
        }
        "mods" => V::List(
            living()?
                .get_attribute_modifiers(attr()?)
                .into_iter()
                .map(|m| V::List(vals![m.id, m.amount, m.operation as i32]))
                .collect(),
        ),
        "delmod" => {
            living()?.remove_attribute_modifier(attr()?, y.str());
            V::Null
        }
        "addmod" => {
            living()?.add_attribute_modifier(
                attr()?,
                &AttributeModifier {
                    id: y.str().into(),
                    amount: z.num(),
                    operation: match arg(4).int() {
                        1 => ModifierOperation::MultiplyBase,
                        2 => ModifierOperation::MultiplyTotal,
                        _ => ModifierOperation::Add,
                    },
                },
            );
            V::Null
        }
        "equipment" => try_item(living()?.get_equipment(equipment(x.str()).ok_or("unknown slot")?))?,
        "setequipment" => {
            let l = living()?;
            let slot = equipment(x.str()).ok_or("unknown slot")?;
            l.set_equipment(slot, stack(y, l.get_equipment(slot))?);
            V::Null
        }
        "effects" => V::List(
            living()?
                .get_active_effects()
                .iter()
                .map(|s| {
                    V::List(vals![
                        key(s.effect_type),
                        s.duration,
                        i32::from(s.amplifier),
                        s.ambient,
                        s.show_particles,
                        s.show_icon
                    ])
                })
                .collect(),
        ),
        "addeffect" => {
            let Some(effect_type) = status_effect_type(x.str()) else {
                return Ok(false.into());
            };
            living()?.add_effect(StatusEffectInstance {
                effect_type,
                duration: y.int() as u32,
                amplifier: z.int() as u8,
                ambient: arg(4).bool(),
                show_particles: arg(5).bool(),
                show_icon: arg(6).bool(),
            });
            true.into()
        }
        "deleffect" => status_effect_type(x.str())
            .is_some_and(|t| e.as_living().is_some_and(|l| l.remove_effect(t)))
            .into(),
        "cleareffects" => {
            living()?.clear_effects();
            V::Null
        }
        "mob" | "setmob" => {
            use world::MobData::*;
            let m = mob()?;
            let mut data = m.get_mob_data();
            let set = op == "setmob";
            macro_rules! field {
                ($v:expr,$value:expr) => {{
                    if set {
                        $v = $value;
                    }
                    V::from($v)
                }};
            }
            let value = match (&mut data, x.str()) {
                (Sheep(s), "sheared") => field!(s.is_sheared, y.bool()),
                (Sheep(s), "color") => {
                    if set {
                        s.color = dye_color(y.str()).unwrap_or(s.color);
                    }
                    key(s.color).into()
                }
                (Zombie(s), "baby") => field!(s.is_baby, y.bool()),
                (Zombie(s), "doors") => field!(s.can_break_doors, y.bool()),
                (Slime(s), "size") => field!(s.size, y.int() as i32),
                (Creeper(s), "powered") => field!(s.is_powered, y.bool()),
                (Creeper(s), "ignited") => field!(s.is_ignited, y.bool()),
                (Creeper(s), "fuse") => field!(s.fuse, y.int() as i32),
                (Creeper(s), "radius") => {
                    if set {
                        s.explosion_radius = y.int().clamp(0, 255) as u8;
                    }
                    i32::from(s.explosion_radius).into()
                }
                (Wolf(s), "sitting") => field!(s.is_sitting, y.bool()),
                (Wolf(s), "angry") => field!(s.is_angry, y.bool()),
                (Cat(s), "sitting") => field!(s.is_sitting, y.bool()),
                (Fox(s), "sitting") => field!(s.is_sitting, y.bool()),
                (Fox(s), "sleeping") => field!(s.is_sleeping, y.bool()),
                (IronGolem(s), "created") => field!(s.is_player_created, y.bool()),
                (Villager(s), "level") => {
                    if set {
                        s.level = y.int().clamp(1, 5) as u8;
                    }
                    i32::from(s.level).into()
                }
                (Villager(s), "experience") => field!(s.experience, y.int() as u32),
                _ => return Ok(V::Null),
            };
            if set {
                m.set_mob_data(data).into()
            } else {
                value
            }
        }
        "ai" => e.as_mob().is_some_and(|m| !m.is_ai_disabled()).into(),
        "setai" => {
            if let Some(m) = e.as_mob() {
                m.set_ai_disabled(!b)
            }
            V::Null
        }
        "target" => mob()?.get_target().as_ref().map(info).into(),
        "settarget" => {
            mob()?.set_target(find(x.str()));
            V::Null
        }
        "navigate" => mob()?.navigate_to_pos(pos(), arg(4).num()).into(),
        "follow" => find(x.str())
            .is_some_and(|t| e.as_mob().is_some_and(|m| m.navigate_to_entity(t, y.num())))
            .into(),
        "stop" => {
            mob()?.stop_navigation();
            V::Null
        }
        "navigating" => mob()?.is_navigating().into(),
        "look" => {
            mob()?.look_at(pos());
            V::Null
        }
        "data" => e
            .get_custom_data("bukkit", "pdc")
            .and_then(|t| match t.tags.get(t.root as usize) {
                Some(NbtTag::StringTag(s)) => Some(s.clone()),
                _ => None,
            })
            .into(),
        "setdata" => {
            e.set_custom_data(
                "bukkit",
                "pdc",
                &NbtTree {
                    root: 0,
                    tags: vec![NbtTag::StringTag(x.str().into())],
                },
            );
            V::Null
        }
        "fire" => e.get_fire_ticks().into(),
        "setfire" => {
            e.set_fire_ticks(n);
            V::Null
        }
        "fall" => e.get_fall_distance().into(),
        "setfall" => {
            e.set_fall_distance(f);
            V::Null
        }
        "gravity" => e.has_gravity().into(),
        "setgravity" => {
            e.set_has_gravity(b);
            V::Null
        }
        "invisible" => e.is_invisible().into(),
        "setinvisible" => {
            e.set_invisible(b);
            V::Null
        }
        "glowing" => e.is_glowing().into(),
        "setglowing" => {
            e.set_glowing(b);
            V::Null
        }
        "silent" => e.is_silent().into(),
        "setsilent" => {
            e.set_silent(b);
            V::Null
        }
        "invulnerable" => e.is_invulnerable().into(),
        "setinvulnerable" => {
            e.set_invulnerable(b);
            V::Null
        }
        "visible" => e.is_custom_name_visible().into(),
        "setvisible" => {
            e.set_custom_name_visible(b);
            V::Null
        }
        "visual" => e.has_visual_fire().into(),
        "setvisual" => {
            e.set_visual_fire(b);
            V::Null
        }
        "ticks" => e.get_ticks_lived().into(),
        "setticks" => {
            e.set_ticks_lived(n);
            V::Null
        }
        "freeze" => e.get_freeze_ticks().into(),
        "setfreeze" => {
            e.set_freeze_ticks(n);
            V::Null
        }
        "maxfreeze" => e.get_max_freeze_ticks().into(),
        "frozen" => e.is_frozen().into(),
        "air" => e.get_remaining_air().into(),
        "setair" => {
            e.set_remaining_air(n);
            V::Null
        }
        "maxair" => e.get_max_air().into(),
        "width" => e.get_width().into(),
        "height" => e.get_height().into(),
        "eye" => e.get_eye_height().into(),
        "water" => e.is_in_water().into(),
        "rain" => e.is_in_water_or_rain().into(),
        "lava" => e.is_in_lava().into(),
        "valid" => e.is_valid().into(),
        "swimming" => e.is_swimming().into(),
        "setswimming" => {
            e.set_swimming(b);
            V::Null
        }
        "health" => living()?.get_health().into(),
        "sethealth" => {
            if f <= 0.0 { kill(&e); }
            if f > 0.0 || living()?.get_health() > 0.0 { living()?.set_health(f); }
            V::Null
        }
        "max" => living()?.get_max_health().into(),
        "setmax" => {
            living()?.set_max_health(f);
            V::Null
        }
        "absorption" => living()?.get_absorption().into(),
        "setabsorption" => {
            living()?.set_absorption(f);
            V::Null
        }
        "nodamage" => living()?.get_no_damage_ticks().into(),
        "setnodamage" => {
            living()?.set_no_damage_ticks(n);
            V::Null
        }
        "lastdamage" => living()?.get_last_damage().into(),
        "setlastdamage" => {
            living()?.set_last_damage(f);
            V::Null
        }
        "climbing" => living()?.is_climbing().into(),
        "sleeping" => living()?.is_sleeping().into(),
        "gliding" => living()?.is_gliding().into(),
        "blocking" => living()?.is_blocking().into(),
        "riptiding" => living()?.is_riptiding().into(),
        _ => return Err(format!("unknown entity operation {op}")),
    })
}
