use crate::{ChunkBuffer, V, link, ops, vals, warn};
use std::time::Duration;

// The first phase owns a fresh buffer. Subsequent phases keep its blocks and biomes.
pub fn generate(id: u32, chunk: &ChunkBuffer) {
    let Some(link) = link() else { return };
    let args = vals![id, chunk.get_x(), chunk.get_z()];
    let Some(reply) = link.call("generate", &args, Duration::from_secs(30)) else { return };
    if !reply.is_null() && let Err(e) = apply(chunk, &reply) {
        warn(&format!("Bad chunk from generator {id}: {e}"));
    }
}

struct Palette<'a, T> {
    entries: Vec<T>,
    bytes: &'a [u8],
}

impl<'a, T: Copy> Palette<'a, T> {
    fn read(value: &'a V, count: usize, resolve: impl Fn(&str) -> Result<T,String>) -> Result<Self,String> {
        let names = value.at(0).list();
        let bytes = value.at(1).bytes();
        let width = match names.len() {
            1 => 0,
            2..=256 => 1,
            257..=65536 => 2,
            _ => return Err("invalid palette size".into()),
        };
        if bytes.len() != count * width { return Err("wrong index count".into()); }
        let entries = names.iter().map(|n| resolve(n.str())).collect::<Result<Vec<_>,_>>()?;
        let p = Self { entries, bytes };
        if width != 0 && (0..count).any(|i| p.index(i) >= names.len()) {
            return Err("invalid palette index".into());
        }
        Ok(p)
    }

    fn index(&self, i: usize) -> usize {
        match self.entries.len() {
            1 => 0,
            2..=256 => self.bytes[i] as usize,
            _ => u16::from_be_bytes([self.bytes[i*2], self.bytes[i*2+1]]) as usize,
        }
    }

    fn get(&self, i: usize) -> T { self.entries[self.index(i)] }
}

fn apply(c: &ChunkBuffer, reply: &V) -> Result<(),String> {
    let min = c.get_min_y();
    let height = c.get_height() as usize;
    let blocks = Palette::read(reply.at(0), height*256, ops::parse_state)?;
    let biomes = Palette::read(reply.at(1), height*4, |s| ops::biome(s).ok_or_else(|| format!("unknown biome {s}")))?;
    if biomes.entries.len() == 1 {
        c.fill_biome(biomes.get(0));
    } else {
        for i in 0..height*4 {
            c.set_biome((i%4*4) as u8, min+(i/16*4) as i32, (i/4%4*4) as u8, biomes.get(i));
        }
    }
    if blocks.entries.len()==1 && blocks.get(0)==0 { return Ok(()); }
    for y in 0..height {
        let start = y*256;
        let level = min+y as i32;
        let first = blocks.get(start);
        if (1..256).all(|i| blocks.get(start+i)==first) {
            if first!=0 { c.fill_layer(level,first); }
        } else {
            for i in 0..256 {
                let state = blocks.get(start+i);
                if state!=0 { c.set_block_state_id((i%16) as u8, level, (i/16) as u8, state); }
            }
        }
    }
    Ok(())
}
