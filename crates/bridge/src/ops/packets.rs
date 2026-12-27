use super::{ItemStack, R, V, data_component, nbt, try_item, vals};
use crate::api::pumpkin::plugin::{
    common::{NbtEntry, NbtTag, NbtTree},
    data_components::DataComponent,
};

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

fn next(input: &mut &[u8]) -> Result<usize, String> {
    let mut n = 0usize;
    for shift in (0..35).step_by(7) {
        let (&b, rest) = input.split_first().ok_or("truncated item")?;
        *input = rest;
        if shift == 28 && b > 7 {
            return Err("invalid item VarInt".into());
        }
        n |= usize::from(b & 127) << shift;
        if b < 128 {
            return Ok(n);
        }
    }
    Err("invalid item VarInt".into())
}

fn component(id: usize) -> Result<DataComponent, String> {
    let key = COMPONENTS.lines().nth(id).ok_or("unknown component id")?;
    data_component(&key.replace('/', "_")).ok_or_else(|| format!("unknown component {key}"))
}

fn transient(ty: DataComponent) -> bool {
    matches!(
        ty,
        DataComponent::CreativeSlotLock
            | DataComponent::AdditionalTradeCost
            | DataComponent::MapPostProcessing
    )
}

fn append(tree: &mut NbtTree, key: String, tag: NbtTag) -> Result<(), String> {
    let NbtTag::Compound(root) = &tree.tags[tree.root as usize] else {
        return Err("invalid root".into());
    };
    let idx = root
        .iter()
        .find(|e| e.key == "components")
        .ok_or("missing components")?
        .value as usize;
    let value = tree.tags.len() as u32;
    tree.tags.push(tag);
    let NbtTag::Compound(entries) = &mut tree.tags[idx] else {
        return Err("invalid components".into());
    };
    entries.push(NbtEntry { key, value });
    Ok(())
}

// The host's save codec filters three transient components. Carry them on the link
// using their tag types and restore them with the host's network codec.
pub fn saved(stack: &ItemStack) -> Result<NbtTree, String> {
    let mut tree = stack.to_nbt()?.ok_or("missing item NBT")?;
    for entry in stack.get_components() {
        if !transient(entry.component) {
            continue;
        }
        let name = COMPONENTS
            .lines()
            .nth(entry.component as usize)
            .ok_or("unknown component")?;
        let tag = if entry.component == DataComponent::CreativeSlotLock {
            NbtTag::Compound(vec![])
        } else {
            let mut n = 0u32;
            for (i, b) in entry.value.iter().take(5).enumerate() {
                n |= u32::from(b & 127) << (7 * i);
                if b & 128 == 0 {
                    break;
                }
            }
            NbtTag::Int(n as i32)
        };
        append(&mut tree, name.into(), tag)?;
    }
    Ok(tree)
}

pub fn restore(tree: &NbtTree) -> Result<ItemStack, String> {
    let stack = ItemStack::from_nbt(tree).ok_or("invalid item NBT")?;
    for e in nbt::components(tree) {
        let Some(ty) = data_component(&e.key) else {
            continue;
        };
        if !transient(ty) {
            continue;
        }
        let mut bytes = vec![];
        if ty != DataComponent::CreativeSlotLock {
            let NbtTag::Int(n) = tree.tags[e.value as usize] else {
                return Err("invalid transient component".into());
            };
            var(&mut bytes, n as u32 as usize);
        }
        stack.set_component(ty, &bytes);
    }
    Ok(stack)
}

pub fn write(stack: Option<ItemStack>) -> R {
    let Some(stack) = stack else {
        return Ok(V::Bytes(vec![0]));
    };
    let mut out = vec![];
    let key = stack.get_registry_key();
    var(&mut out, stack.get_count() as usize);
    var(
        &mut out,
        ITEMS
            .lines()
            .position(|k| k == key)
            .ok_or("unknown item id")?,
    );
    let add = stack.get_components();
    let tree = stack.to_nbt()?.ok_or("missing stack")?;
    let entries = nbt::components(&tree);
    let removed: Vec<_> = entries
        .iter()
        .filter_map(|e| e.key.strip_prefix('!'))
        .collect();
    if add.len() + removed.len() > 256 || add.len() + removed.len() < entries.len() {
        return Err("invalid or unserializable component patch".into());
    }
    var(&mut out, add.len());
    var(&mut out, removed.len());
    for entry in add {
        var(&mut out, entry.component as usize);
        out.extend(entry.value);
    }
    for key in removed {
        var(
            &mut out,
            COMPONENTS
                .lines()
                .position(|k| k == key)
                .ok_or("unknown removed component")?,
        );
    }
    Ok(V::Bytes(out))
}

// The host exposes a decoder without its cursor. When a codec normalizes its input
// (e.g. compound key order), find the shortest prefix it can actually decode.
fn consumed(ty: DataComponent, input: &[u8], encoded: &[u8]) -> usize {
    if input.starts_with(encoded) {
        return encoded.len();
    }
    let mut lo = 0;
    let mut hi = input.len();
    while lo < hi {
        let mid = lo + (hi - lo) / 2;
        let probe = ItemStack::new("stone", 1);
        probe.set_component(ty, &input[..mid]);
        if probe.get_components().is_empty() {
            lo = mid + 1;
        } else {
            hi = mid;
        }
    }
    lo
}

pub fn read(mut input: &[u8]) -> R {
    let size = input.len();
    let count = next(&mut input)?;
    if count == 0 {
        return Ok(V::List(vals![(size - input.len()) as u32, V::Null]));
    }
    if count > 99 {
        return Err("invalid item amount".into());
    }
    let key = ITEMS
        .lines()
        .nth(next(&mut input)?)
        .ok_or("unknown item id")?;
    let stack = ItemStack::new(key, count as u8);
    let add = next(&mut input)?;
    let remove = next(&mut input)?;
    if add + remove > 256 {
        return Err("too many item components".into());
    }
    let mut seen = std::collections::HashSet::new();
    for _ in 0..add {
        let id = next(&mut input)?;
        if !seen.insert(id) {
            return Err("duplicate component".into());
        }
        let ty = component(id)?;
        stack.set_component(ty, input);
        let value = stack
            .get_components()
            .into_iter()
            .find(|e| e.component == ty)
            .ok_or("invalid component")?
            .value;
        input = &input[consumed(ty, input, &value)..];
    }
    let result = if remove == 0 {
        try_item(Some(stack))?
    } else {
        let mut tree = saved(&stack)?;
        for _ in 0..remove {
            let id = next(&mut input)?;
            if !seen.insert(id) {
                return Err("duplicate component".into());
            }
            let name = COMPONENTS
                .lines()
                .nth(id)
                .ok_or("unknown removed component")?;
            append(&mut tree, format!("!{name}"), NbtTag::Compound(vec![]))?;
        }
        V::Bytes(nbt::encode(&tree)?)
    };
    Ok(V::List(vals![(size - input.len()) as u32, result]))
}
