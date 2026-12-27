use crate::api::pumpkin::plugin::common::{NbtEntry, NbtTag as Tag, NbtTree};
use std::io::Read;

type Result<T> = std::result::Result<T, String>;

fn take<const N: usize>(input: &mut &[u8]) -> Result<[u8; N]> {
    let mut bytes = [0; N];
    input.read_exact(&mut bytes).map_err(|_| "truncated NBT")?;
    Ok(bytes)
}

fn length(input: &mut &[u8], width: usize) -> Result<usize> {
    let n = u32::from_be_bytes(take(input)?) as usize;
    if n > input.len() / width {
        return Err("invalid NBT length".into());
    }
    Ok(n)
}

// DataInput.readUTF encodes UTF-16 code units separately, including surrogate pairs.
fn string(input: &mut &[u8]) -> Result<String> {
    let n = u16::from_be_bytes(take(input)?) as usize;
    let (mut data, rest) = input.split_at_checked(n).ok_or("truncated string")?;
    *input = rest;
    let mut units = Vec::new();
    while !data.is_empty() {
        let [b] = take(&mut data)?;
        let (mut value, extra) = match b {
            1..=127 => (b, 0),
            192..=223 => (b & 31, 1),
            224..=239 => (b & 15, 2),
            _ => return Err("invalid modified UTF-8".into()),
        };
        let mut unit = u16::from(value);
        for _ in 0..extra {
            [value] = take(&mut data)?;
            if value & 192 != 128 {
                return Err("invalid UTF-8 continuation".into());
            }
            unit = (unit << 6) | u16::from(value & 63);
        }
        units.push(unit);
    }
    String::from_utf16(&units).map_err(|e| e.to_string())
}

fn read(input: &mut &[u8], kind: u8, tags: &mut Vec<Tag>, depth: usize) -> Result<u32> {
    if depth > 128 || tags.len() >= 65536 {
        return Err("NBT limit exceeded".into());
    }
    let index = tags.len();
    tags.push(Tag::Byte(0));
    tags[index] = match kind {
        1 => Tag::Byte(i8::from_be_bytes(take(input)?)),
        2 => Tag::Short(i16::from_be_bytes(take(input)?)),
        3 => Tag::Int(i32::from_be_bytes(take(input)?)),
        4 => Tag::Long(i64::from_be_bytes(take(input)?)),
        5 => Tag::Float(f32::from_be_bytes(take(input)?)),
        6 => Tag::Double(f64::from_be_bytes(take(input)?)),
        7 => {
            let n = length(input, 1)?;
            let (bytes, rest) = input.split_at(n);
            *input = rest;
            Tag::ByteArray(bytes.iter().map(|b| *b as i8).collect())
        }
        8 => Tag::StringTag(string(input)?),
        9 => {
            let [ty] = take(input)?;
            let n = length(input, 1)?;
            if n > 65536 {
                return Err("oversized NBT list".into());
            }
            Tag::ListTag(
                (0..n)
                    .map(|_| read(input, ty, tags, depth + 1))
                    .collect::<Result<_>>()?,
            )
        }
        10 => {
            let mut entries = vec![];
            loop {
                let [ty] = take(input)?;
                if ty == 0 {
                    break;
                }
                entries.push(NbtEntry {
                    key: string(input)?,
                    value: read(input, ty, tags, depth + 1)?,
                });
            }
            Tag::Compound(entries)
        }
        11 => Tag::IntArray(
            (0..length(input, 4)?)
                .map(|_| take(input).map(i32::from_be_bytes))
                .collect::<Result<_>>()?,
        ),
        12 => Tag::LongArray(
            (0..length(input, 8)?)
                .map(|_| take(input).map(i64::from_be_bytes))
                .collect::<Result<_>>()?,
        ),
        _ => return Err("unknown NBT type".into()),
    };
    Ok(index as u32)
}

pub fn decode(mut input: &[u8]) -> Result<NbtTree> {
    if take::<1>(&mut input)? != [10] {
        return Err("expected compound".into());
    }
    string(&mut input)?;
    let mut tags = vec![];
    let root = read(&mut input, 10, &mut tags, 0)?;
    if !input.is_empty() {
        return Err("trailing NBT data".into());
    }
    Ok(NbtTree { root, tags })
}

fn put_string(out: &mut Vec<u8>, s: &str) -> Result<()> {
    let offset = out.len();
    out.extend([0, 0]);
    for n in s.encode_utf16() {
        let last = 128 | (n as u8 & 63);
        match n {
            1..=127 => out.push(n as u8),
            0..=2047 => out.extend([192 | (n >> 6) as u8, last]),
            _ => out.extend([224 | (n >> 12) as u8, 128 | ((n >> 6) as u8 & 63), last]),
        }
    }
    let len = u16::try_from(out.len() - offset - 2).map_err(|_| "NBT string too long")?;
    out[offset..offset + 2].copy_from_slice(&len.to_be_bytes());
    Ok(())
}

fn kind(tag: &Tag) -> u8 {
    match tag {
        Tag::Byte(_) => 1,
        Tag::Short(_) => 2,
        Tag::Int(_) => 3,
        Tag::Long(_) => 4,
        Tag::Float(_) => 5,
        Tag::Double(_) => 6,
        Tag::ByteArray(_) => 7,
        Tag::StringTag(_) => 8,
        Tag::ListTag(_) => 9,
        Tag::Compound(_) => 10,
        Tag::IntArray(_) => 11,
        Tag::LongArray(_) => 12,
    }
}

fn write(out: &mut Vec<u8>, tags: &[Tag], id: u32, depth: usize) -> Result<()> {
    if depth > 128 {
        return Err("NBT too deep".into());
    }
    match &tags[id as usize] {
        Tag::Byte(n) => out.push(*n as u8),
        Tag::Short(n) => out.extend(n.to_be_bytes()),
        Tag::Int(n) => out.extend(n.to_be_bytes()),
        Tag::Long(n) => out.extend(n.to_be_bytes()),
        Tag::Float(n) => out.extend(n.to_be_bytes()),
        Tag::Double(n) => out.extend(n.to_be_bytes()),
        Tag::StringTag(s) => put_string(out, s)?,
        Tag::ByteArray(a) => {
            out.extend((a.len() as u32).to_be_bytes());
            out.extend(a.iter().map(|n| *n as u8));
        }
        Tag::IntArray(a) => {
            out.extend((a.len() as u32).to_be_bytes());
            for n in a {
                out.extend(n.to_be_bytes());
            }
        }
        Tag::LongArray(a) => {
            out.extend((a.len() as u32).to_be_bytes());
            for n in a {
                out.extend(n.to_be_bytes());
            }
        }
        Tag::ListTag(a) => {
            let ty = a.first().map_or(0, |i| kind(&tags[*i as usize]));
            let mixed = a.iter().any(|i| kind(&tags[*i as usize]) != ty);
            out.push(if mixed { 10 } else { ty });
            out.extend((a.len() as u32).to_be_bytes());
            for i in a {
                let t = kind(&tags[*i as usize]);
                if mixed && t != 10 {
                    out.extend([t, 0, 0]);
                }
                write(out, tags, *i, depth + 1)?;
                if mixed && t != 10 {
                    out.push(0);
                }
            }
        }
        Tag::Compound(entries) => {
            let mut sorted: Vec<_> = entries.iter().collect();
            sorted.sort_unstable_by_key(|e| &e.key);
            for entry in sorted {
                out.push(kind(&tags[entry.value as usize]));
                put_string(out, &entry.key)?;
                write(out, tags, entry.value, depth + 1)?;
            }
            out.push(0);
        }
    }
    Ok(())
}

pub fn encode(tree: &NbtTree) -> Result<Vec<u8>> {
    let mut out = vec![10, 0, 0];
    write(&mut out, &tree.tags, tree.root, 0)?;
    Ok(out)
}

pub fn components(tree: &NbtTree) -> &[NbtEntry] {
    if let Tag::Compound(root) = &tree.tags[tree.root as usize]
        && let Some(entry) = root.iter().find(|e| e.key == "components")
        && let Tag::Compound(entries) = &tree.tags[entry.value as usize]
    {
        return entries;
    }
    &[]
}

pub fn count(tree: &NbtTree) -> Option<u8> {
    let Tag::Compound(root) = &tree.tags[tree.root as usize] else {
        return None;
    };
    let i = root.iter().find(|e| e.key == "count")?.value;
    let Tag::Int(n) = tree.tags[i as usize] else {
        return None;
    };
    (1..=99).contains(&n).then_some(n as u8)
}

// Compare before re-parsing: some host codecs normalize values or omit transient components.
pub fn same_saved_data(a: &NbtTree, b: &NbtTree) -> Result<bool> {
    Ok(encode(a)? == encode(b)?)
}
