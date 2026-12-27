//! Blocks by number: the table of the server, and whole areas at once.
use crate::{
    api::pumpkin::plugin::{
        common::BlockPos,
        world::{self, BlockFlags, World},
    },
    link::V,
    vals,
};

/// Every block: name, first state, default state, properties, then what its default state is like.
pub fn table() -> V {
    let count = world::get_block_state_count();
    let (mut out, mut seen, mut id) = (Vec::new(), 0, 0u16);
    while seen < count {
        let states = world::get_states_for_block_id(id);
        id += 1;
        let Some(first) = states.iter().min_by_key(|s| s.id) else { if u32::from(id) > count { break } else { continue } };
        seen += states.len() as u32;
        let b = world::get_block_from_state(first);
        let mut props: Vec<(String, Vec<&str>)> = Vec::new();
        let mut order: Vec<_> = states.iter().collect();
        order.sort_by_key(|s| s.id);
        for s in &order {
            for (i, (k, v)) in s.properties.iter().enumerate() {
                if props.len() <= i { props.push((k.clone(), Vec::new())); }
                if !props[i].1.contains(&v.as_str()) { props[i].1.push(v); }
            }
        }
        let props: Vec<String> = props.iter().map(|(k, v)| format!("{k}={}", v.join(","))).collect();
        let d = order.iter().find(|s| s.id == b.default_state_id).unwrap_or(&order[0]);
        let flags = [d.is_air, d.is_liquid, d.is_solid, d.is_full_cube, d.is_solid_block, d.has_random_ticks, d.burnable, d.tool_required, d.replaceable, d.block_entity_type != u16::MAX]
            .iter().enumerate().map(|(i, b)| i64::from(*b) << i).sum::<i64>();
        let light: Vec<u8> = order.iter().map(|s| s.luminance).collect();
        out.push(V::List(vals![
            b.name.trim_start_matches("minecraft:"), i32::from(first.id), i32::from(b.default_state_id), props.join(";"), flags, b.hardness, b.blast_resistance, b.slipperiness,
            i32::from(d.opacity), i32::from(d.map_color), format!("{:?}", d.piston_behavior).rsplit("::").next().unwrap_or(""), V::Bytes(light)
        ]));
    }
    V::List(out)
}

/// The server gives at most 32768 blocks a call: whole layers.
pub fn ids(w: &World, (x, y, z): (i32, i32, i32), (dx, dy, dz): (i32, i32, i32)) -> Vec<u16> {
    let layers = (32768 / (dx * dz).max(1)).max(1);
    (0..dy).step_by(layers as usize).flat_map(|from| w.get_block_state_ids(BlockPos { x, y: y + from, z }, (dx, layers.min(dy - from), dz))).collect()
}

/// State numbers of a box, x fastest, then z, then y.
pub fn read(w: &World, x: i32, y: i32, z: i32, (dx, dy, dz): (i32, i32, i32)) -> V {
    // As in Bukkit, reading a block brings its chunk.
    for cx in x >> 4..=(x + dx - 1) >> 4 { for cz in z >> 4..=(z + dz - 1) >> 4 { if !w.is_chunk_loaded(cx, cz) { crate::held::load(w, cx, cz, true); } } }
    V::Bytes(ids(w, (x, y, z), (dx, dy, dz)).into_iter().flat_map(u16::to_be_bytes).collect())
}

/// Sets blocks from records of x, y, z (4 bytes each) and state (2 bytes).
pub fn write(w: &World, b: &[u8], flags: BlockFlags) {
    for r in b.as_chunks::<14>().0 {
        let n = |i: usize| i32::from_be_bytes([r[i], r[i + 1], r[i + 2], r[i + 3]]);
        w.set_block_state(BlockPos { x: n(0), y: n(4), z: n(8) }, u16::from_be_bytes([r[12], r[13]]), flags);
    }
}
