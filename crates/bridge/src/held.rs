//! Chunks that plugins asked for stay in memory for ten seconds, as on the reference server: a plugin loads a chunk
//! and only looks at it a moment later.
use crate::{
    api::pumpkin::plugin::world::{Chunk, World},
    ops::{world, world_name},
};
use std::{
    collections::BTreeMap,
    sync::Mutex,
    time::{Duration, Instant},
};

const STAY: Duration = Duration::from_secs(10);
/// By world and place: until when.
static HELD: Mutex<BTreeMap<(String, i32, i32), Instant>> = Mutex::new(BTreeMap::new());

pub fn load(w: &World, x: i32, z: i32, generate: bool) -> bool { take(w, x, z, generate).is_some() }
pub fn take(w: &World, x: i32, z: i32, generate: bool) -> Option<Chunk> {
    // One that is leaving memory at this very moment is there the next time.
    let chunk = w.load_chunk(x, z, generate).or_else(|| w.load_chunk(x, z, generate));
    if chunk.is_some() {
        let until = Instant::now() + STAY;
        let mut held = HELD.lock().unwrap();
        let key = (world_name(w), x, z);
        if let Some(t) = held.get_mut(&key) { *t = until }
        else if !w.is_chunk_force_loaded(x, z) {
            w.set_chunk_force_loaded(x, z, true);
            held.insert(key, until);
        }
    }
    chunk
}

/// Kept for good by a plugin or a command, and not just for a moment by us.
pub fn forced(w: &World, x: i32, z: i32) -> bool { w.is_chunk_force_loaded(x, z) && !HELD.lock().unwrap().contains_key(&(world_name(w), x, z)) }
pub fn force(w: &World, x: i32, z: i32, on: bool) {
    HELD.lock().unwrap().remove(&(world_name(w), x, z));
    w.set_chunk_force_loaded(x, z, on);
}

/// Lets go of what was held long enough.
pub fn tick() {
    let now = Instant::now();
    let mut over = vec![];
    HELD.lock().unwrap().retain(|k, t| { let stays = *t > now; if !stays { over.push(k.clone()) } stays });
    for k in over {
        if let Ok(w) = world(&k.0) { w.set_chunk_force_loaded(k.1, k.2, false) }
    }
}
/// Before the world is saved for the last time.
pub fn release() {
    for (k, _) in std::mem::take(&mut *HELD.lock().unwrap()) {
        if let Ok(w) = world(&k.0) { w.set_chunk_force_loaded(k.1, k.2, false) }
    }
}
