//! Reads Java class files: constant pool, members and the calls made by each method. No code is executed.
use std::collections::BTreeSet;

#[derive(Clone, Debug, PartialEq, Eq, Hash, PartialOrd, Ord)]
pub struct MemberRef { pub class: String, pub name: String, pub desc: String }

#[derive(Clone, Debug)]
enum C {
    None,
    Utf8(String),
    Index(u16),
    Pair(u16, u16),
    Handle(u16),
    Dynamic(u16),
}

pub struct Method {
    pub name: String,
    pub desc: String,
    pub access: u16,
    pub calls: Vec<MemberRef>,
    pub fields: Vec<MemberRef>,
    pub news: BTreeSet<String>,
    /// Classes named in the code: casts, class constants, array creation.
    pub classes: BTreeSet<String>,
    pub strings: Vec<String>,
    /// Runtime annotations of the method.
    pub annotations: Vec<String>,
}

pub struct Class {
    pub name: String,
    pub parent: Option<String>,
    pub interfaces: Vec<String>,
    pub access: u16,
    pub major: u16,
    pub methods: Vec<Method>,
    pub field_names: Vec<String>,
}

struct R<'a> { b: &'a [u8], at: usize }
impl<'a> R<'a> {
    fn take(&mut self, n: usize) -> Option<&'a [u8]> {
        let s = self.b.get(self.at..self.at.checked_add(n)?)?;
        self.at += n;
        Some(s)
    }
    fn u8(&mut self) -> Option<u8> { Some(self.take(1)?[0]) }
    fn u16(&mut self) -> Option<u16> { Some(u16::from_be_bytes(self.take(2)?.try_into().ok()?)) }
    fn u32(&mut self) -> Option<u32> { Some(u32::from_be_bytes(self.take(4)?.try_into().ok()?)) }
}

struct Pool(Vec<C>, Vec<u16>);
impl Pool {
    fn utf(&self, i: u16) -> Option<&str> { if let C::Utf8(s) = self.0.get(i as usize)? { Some(s) } else { None } }
    fn index(&self, i: u16) -> Option<&str> { if let C::Index(n) = self.0.get(i as usize)? { self.utf(*n) } else { None } }
    fn member(&self, i: u16) -> Option<MemberRef> {
        let C::Pair(c, nt) = self.0.get(i as usize)? else { return None };
        let C::Pair(n, d) = self.0.get(*nt as usize)? else { return None };
        Some(MemberRef { class: element(self.index(*c)?).into(), name: self.utf(*n)?.into(), desc: self.utf(*d)?.into() })
    }
}

/// Class of an array type, or the name itself.
fn element(s: &str) -> &str {
    let t = s.trim_start_matches('[');
    if t.len() == s.len() { s } else { t.strip_prefix('L').map_or("", |x| x.trim_end_matches(';')) }
}

/// Class names in a descriptor.
pub fn types(desc: &str) -> impl Iterator<Item = &str> {
    let mut rest = desc;
    std::iter::from_fn(move || {
        // Primitive letters never include L, so the next one starts a class name.
        let s = &rest[rest.find('L')? + 1..];
        let (name, after) = s.split_once(';')?;
        rest = after;
        Some(name)
    })
}

pub fn parse(b: &[u8]) -> Option<Class> {
    let mut r = R { b, at: 0 };
    if r.u32()? != 0xCAFE_BABE { return None; }
    r.u16()?;
    let major = r.u16()?;
    let n = r.u16()? as usize;
    let mut pool = vec![C::None];
    while pool.len() < n {
        let tag = r.u8()?;
        let c = match tag {
            1 => { let n = r.u16()? as usize; C::Utf8(String::from_utf8_lossy(r.take(n)?).into_owned()) }
            3 | 4 => { r.u32()?; C::None }
            5 | 6 => { r.take(8)?; pool.push(C::None); C::None }
            7 | 8 | 16 | 19 | 20 => C::Index(r.u16()?),
            9..=12 => C::Pair(r.u16()?, r.u16()?),
            15 => { r.u8()?; C::Handle(r.u16()?) }
            17 | 18 => { let b = r.u16()?; r.u16()?; C::Dynamic(b) }
            _ => return None,
        };
        pool.push(c);
    }
    let mut p = Pool(pool, vec![]);
    let access = r.u16()?;
    let name = p.index(r.u16()?)?.to_string();
    let parent = r.u16()?;
    let parent = p.index(parent).map(Into::into);
    let mut interfaces = vec![];
    for _ in 0..r.u16()? { interfaces.push(p.index(r.u16()?)?.to_string()); }
    let mut field_names = vec![];
    for _ in 0..r.u16()? {
        r.u16()?;
        field_names.push(p.utf(r.u16()?)?.to_string());
        r.u16()?;
        for _ in 0..r.u16()? { r.u16()?; let n = r.u32()? as usize; r.take(n)?; }
    }
    let mut raw = vec![];
    for _ in 0..r.u16()? {
        let (a, n, d) = (r.u16()?, p.utf(r.u16()?)?.to_string(), p.utf(r.u16()?)?.to_string());
        let mut code = None;
        let mut notes = vec![];
        for _ in 0..r.u16()? {
            let what = r.u16()?;
            let n = r.u32()? as usize;
            let body = r.take(n)?;
            if p.utf(what) == Some("Code") { code = Some(body); }
            // The event annotation has only constant and enum values, a plain search is enough.
            if p.utf(what) == Some("RuntimeVisibleAnnotations") && body.len() > 4 {
                notes = body[2..].windows(2).filter_map(|w| p.utf(u16::from_be_bytes([w[0], w[1]]))).filter(|s| s.starts_with('L') && s.ends_with(';')).map(|s| s[1..s.len() - 1].to_string()).collect();
            }
        }
        raw.push((a, n, d, code, notes));
    }
    // Bootstrap methods: their handles are the bodies of lambdas and method references.
    let mut boot: Vec<Vec<u16>> = vec![];
    for _ in 0..r.u16().unwrap_or(0) {
        let what = r.u16()?;
        let n = r.u32()? as usize;
        let body = r.take(n)?;
        if p.utf(what) == Some("BootstrapMethods") {
            let mut q = R { b: body, at: 0 };
            for _ in 0..q.u16()? {
                let mut v = vec![q.u16()?];
                for _ in 0..q.u16()? { v.push(q.u16()?); }
                boot.push(v);
            }
        }
    }
    p.1 = vec![];
    let mut methods = vec![];
    for (access, name, desc, code, annotations) in raw {
        let mut m = Method { name, desc, access, calls: vec![], fields: vec![], news: BTreeSet::new(), classes: BTreeSet::new(), strings: vec![], annotations };
        if let Some(c) = code { scan(c, &p, &boot, &mut m)?; }
        methods.push(m);
    }
    Some(Class { name, parent, interfaces, access, major, methods, field_names })
}

fn scan(body: &[u8], p: &Pool, boot: &[Vec<u16>], m: &mut Method) -> Option<()> {
    let mut r = R { b: body, at: 4 };
    let n = r.u32()? as usize;
    let mut c = R { b: r.take(n)?, at: 0 };
    let constant = |i: u16, m: &mut Method| match p.0.get(i as usize) {
        Some(C::Index(u)) => if let Some(s) = p.utf(*u) { m.strings.push(s.into()); },
        Some(C::Handle(h)) => if let Some(x) = p.member(*h) { m.calls.push(x); },
        _ => {}
    };
    while c.at < n {
        let at = c.at;
        let op = c.u8()?;
        match op {
            0x10 | 0xBC | 0x15..=0x19 | 0x36..=0x3A | 0xA9 => { c.u8()?; }
            0x12 => { let i = c.u8()?; constant(i.into(), m); }
            0x13 => { let i = c.u16()?; constant(i, m); }
            0x11 | 0x14 | 0x84 | 0x99..=0xA8 | 0xC6 | 0xC7 => { c.u16()?; }
            0xB2..=0xB5 => { let i = c.u16()?; if let Some(x) = p.member(i) { m.fields.push(x); } }
            0xB6..=0xB8 => { let i = c.u16()?; if let Some(x) = p.member(i) { m.calls.push(x); } }
            0xB9 => { let i = c.u16()?; c.u16()?; if let Some(x) = p.member(i) { m.calls.push(x); } }
            0xBA => {
                let i = c.u16()?;
                c.u16()?;
                if let Some(C::Dynamic(b)) = p.0.get(i as usize) {
                    for a in boot.get(*b as usize).into_iter().flatten() {
                        if let Some(C::Handle(h)) = p.0.get(*a as usize) { if let Some(x) = p.member(*h) { m.calls.push(x); } }
                    }
                }
            }
            0xBB => { let i = c.u16()?; if let Some(s) = p.index(i) { m.news.insert(s.into()); } }
            0xBD | 0xC0 | 0xC1 => { let i = c.u16()?; if let Some(s) = p.index(i) { m.classes.insert(element(s).into()); } }
            0xC5 => { let i = c.u16()?; c.u8()?; if let Some(s) = p.index(i) { m.classes.insert(element(s).into()); } }
            0xC8 | 0xC9 => { c.u32()?; }
            0xC4 => { let o = c.u8()?; c.u16()?; if o == 0x84 { c.u16()?; } }
            0xAA | 0xAB => {
                c.at = at + 1 + (3 - at % 4);
                c.u32()?;
                if op == 0xAA {
                    let (lo, hi) = (c.u32()? as i32, c.u32()? as i32);
                    c.take(usize::try_from(i64::from(hi) - i64::from(lo) + 1).ok()? * 4)?;
                } else {
                    let k = c.u32()? as usize;
                    c.take(k.checked_mul(8)?)?;
                }
            }
            _ => {}
        }
    }
    Some(())
}
