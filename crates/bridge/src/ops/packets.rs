use super::{ItemStack, R, V, data_component, item, nbt, vals};
use crate::api::pumpkin::plugin::{common::{NbtTag, NbtEntry}, data_components::DataComponent};

// Registry order from Pumpkin's protocol 779 assets/items.json and data_component.json.
const ITEMS: &str = include_str!("items.txt");
const COMPONENTS: &str = include_str!("data_component.txt");

fn var(out: &mut Vec<u8>, mut n: usize) {
    while n >= 128 {
        out.push((n as u8) | 128);
        n >>= 7;
    }
    out.push(n as u8);
}

fn next(input: &mut &[u8]) -> Result<usize,String> {
    let mut n = 0usize;
    for shift in (0..35).step_by(7) {
        let (&b,rest) = input.split_first().ok_or("truncated item")?;
        *input = rest;
        if shift == 28 && b > 7 { return Err("invalid item VarInt".into()); }
        n |= usize::from(b & 127) << shift;
        if b < 128 { return Ok(n); }
    }
    Err("invalid item VarInt".into())
}

fn component(id: usize) -> Result<DataComponent,String> {
    let key = COMPONENTS.lines().nth(id).ok_or("unknown component id")?;
    data_component(&key.replace('/',"_")).ok_or_else(|| format!("unknown component {key}"))
}

pub fn write(stack: Option<ItemStack>) -> R {
    let Some(stack) = stack else { return Ok(V::Bytes(vec![0])); };
    let mut out = vec![];
    let key = stack.get_registry_key();
    var(&mut out,stack.get_count() as usize);
    var(&mut out,ITEMS.lines().position(|k| k == key).ok_or("unknown item id")?);
    let add = stack.get_components();
    let tree = stack.to_nbt()?.ok_or("missing stack")?;
    let entries = nbt::components(&tree);
    let removed: Vec<_> = entries.iter().filter_map(|e| e.key.strip_prefix('!')).collect();
    if add.len()+removed.len() > 256 || add.len()+removed.len() < entries.len() {
        return Err("invalid or unserializable component patch".into());
    }
    var(&mut out,add.len());
    var(&mut out,removed.len());
    for entry in add {
        var(&mut out,entry.component as usize);
        out.extend(entry.value);
    }
    for key in removed {
        var(&mut out,COMPONENTS.lines().position(|k| k == key).ok_or("unknown removed component")?);
    }
    Ok(V::Bytes(out))
}

// The host exposes a decoder without its cursor. When a codec normalizes its input
// (e.g. compound key order), find the shortest prefix it can actually decode.
fn consumed(ty: DataComponent, input: &[u8], encoded: &[u8]) -> usize {
    if input.starts_with(encoded) { return encoded.len(); }
    let mut lo = 0;
    let mut hi = input.len();
    while lo < hi {
        let mid = lo + (hi-lo)/2;
        let probe = ItemStack::new("stone", 1);
        probe.set_component(ty, &input[..mid]);
        if probe.get_components().is_empty() { lo = mid + 1; } else { hi = mid; }
    }
    lo
}

pub fn read(mut input: &[u8]) -> R {
    let size = input.len();
    let count = next(&mut input)?;
    if count == 0 { return Ok(V::List(vals![(size-input.len()) as u32,V::Null])); }
    if count > 99 { return Err("invalid item amount".into()); }
    let key = ITEMS.lines().nth(next(&mut input)?).ok_or("unknown item id")?;
    let stack = ItemStack::new(key,count as u8);
    let add = next(&mut input)?;
    let remove = next(&mut input)?;
    if add+remove > 256 { return Err("too many item components".into()); }
    let mut seen = std::collections::HashSet::new();
    for _ in 0..add {
        let id = next(&mut input)?;
        if !seen.insert(id) { return Err("duplicate component".into()); }
        let ty = component(id)?;
        stack.set_component(ty,input);
        let value = stack.get_components().into_iter().find(|e| e.component == ty).ok_or("invalid component")?.value;
        input = &input[consumed(ty,input,&value)..];
    }
    let result = if remove == 0 { item(Some(stack)) } else {
        let mut tree = stack.to_nbt()?.ok_or("missing stack")?;
        let NbtTag::Compound(root) = &tree.tags[tree.root as usize] else { return Err("invalid root".into()); };
        let idx = root.iter().find(|e| e.key=="components").ok_or("missing components")?.value as usize;
        let value = tree.tags.len() as u32;
        tree.tags.push(NbtTag::Compound(vec![]));
        let NbtTag::Compound(entries) = &mut tree.tags[idx] else { return Err("invalid components".into()); };
        for _ in 0..remove {
            let id = next(&mut input)?;
            if !seen.insert(id) { return Err("duplicate component".into()); }
            let name = COMPONENTS.lines().nth(id).ok_or("unknown removed component")?;
            entries.push(NbtEntry { key: format!("!{name}"), value });
        }
        V::Bytes(nbt::encode(&tree)?)
    };
    Ok(V::List(vals![(size-input.len()) as u32,result]))
}
