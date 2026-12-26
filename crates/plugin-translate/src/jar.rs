//! Opens a plugin archive with bounds, and reads its description.
use crate::class::{Class, parse};
use std::{collections::BTreeMap, io::Read, path::Path};

const MAX_FILES: usize = 60_000;
const MAX_TOTAL: u64 = 512 << 20;

pub struct Jar {
    pub file: String,
    pub classes: BTreeMap<String, Class>,
    pub class_bytes: BTreeMap<String, Vec<u8>>,
    pub resources: BTreeMap<String, Vec<u8>>,
    pub yml: Yml,
}

/// The part of plugin.yml that matters here.
#[derive(Default, Clone, Debug)]
pub struct Yml {
    pub name: String,
    pub version: String,
    pub main: String,
    pub depend: Vec<String>,
    pub libraries: Vec<String>,
    /// `loader` or `bootstrapper` of paper-plugin.yml.
    pub paper_code: bool,
    pub paper_only: bool,
}

/// Highest class version understood, by directory of multi-release archives.
const JAVA: u32 = 25;

pub fn open(path: &Path) -> Result<Jar, String> {
    let f = std::fs::File::open(path).map_err(|e| e.to_string())?;
    let mut z = zip::ZipArchive::new(f).map_err(|_| "this file is not a readable jar")?;
    if z.len() > MAX_FILES { return Err("too many files in the jar".into()); }
    let mut left = MAX_TOTAL;
    let (mut raw, mut versions): (BTreeMap<String, Vec<u8>>, BTreeMap<String, (u32, Vec<u8>)>) = Default::default();
    for i in 0..z.len() {
        let e = z.by_index(i).map_err(|e| format!("damaged jar: {e}"))?;
        if e.is_dir() { continue; }
        let name = e.name().to_string();
        if name.starts_with('/') || name.split(['/', '\\']).any(|p| p == "..") { return Err(format!("unsafe path in the jar: {name}")); }
        let mut b = vec![];
        e.take(left + 1).read_to_end(&mut b).map_err(|e| format!("damaged jar: {e}"))?;
        left = left.checked_sub(b.len() as u64).ok_or("the jar is too large once unpacked")?;
        if let Some((v, n)) = name.strip_prefix("META-INF/versions/").and_then(|r| r.split_once('/')) {
            let v = v.parse().unwrap_or(0);
            if v <= JAVA && versions.get(n).is_none_or(|x| x.0 < v) { versions.insert(n.into(), (v, b)); }
        } else {
            raw.insert(name, b);
        }
    }
    for (n, (_, b)) in versions { raw.insert(n, b); }
    let text = |n: &str| raw.get(n).map(|b| String::from_utf8_lossy(b).into_owned());
    let (plugin, paper) = (text("plugin.yml"), text("paper-plugin.yml"));
    if plugin.is_none() && paper.is_none() { return Err(kind_of(&raw)); }
    let mut yml = read_yml(plugin.as_deref().or(paper.as_deref()).unwrap_or(""));
    yml.paper_only = plugin.is_none();
    if let Some(p) = &paper { let q = read_yml(p); yml.paper_code = q.paper_code; }
    let mut j = Jar { file: path.file_name().unwrap_or_default().to_string_lossy().into(), classes: BTreeMap::new(), class_bytes: BTreeMap::new(), resources: BTreeMap::new(), yml };
    for (n, b) in raw {
        if let Some(c) = n.strip_suffix(".class") {
            // These carry no code and disturb the build.
            if c.ends_with("package-info") || c.ends_with("module-info") { continue; }
            // Class name is trusted from the file, never from the path.
            match parse(&b) {
                Some(k) if k.name == c => { j.class_bytes.insert(c.into(), b); j.classes.insert(c.into(), k); }
                _ => {}
            }
        } else {
            j.resources.insert(n, b);
        }
    }
    if j.yml.name.is_empty() || !j.yml.name.chars().all(|c| c.is_ascii_alphanumeric() || "_-. ".contains(c)) { return Err("plugin.yml has no valid name".into()); }
    if !j.classes.contains_key(&j.yml.main.replace('.', "/")) { return Err(format!("main class {} is not in the jar", j.yml.main)); }
    Ok(j)
}

fn kind_of(raw: &BTreeMap<String, Vec<u8>>) -> String {
    for (f, k) in [("fabric.mod.json", "a Fabric mod"), ("quilt.mod.json", "a Quilt mod"), ("META-INF/neoforge.mods.toml", "a NeoForge mod"), ("META-INF/mods.toml", "a Forge mod"),
        ("mcmod.info", "an old Forge mod"), ("velocity-plugin.json", "a Velocity proxy plugin"), ("bungee.yml", "a BungeeCord proxy plugin")] {
        if raw.contains_key(f) { return format!("this is {k}, not a Bukkit plugin"); }
    }
    "no plugin.yml: this is not a Bukkit plugin".into()
}

/// Top level keys of the description; nested sections are left to the server.
fn read_yml(s: &str) -> Yml {
    let mut y = Yml::default();
    let mut lists: BTreeMap<String, Vec<String>> = BTreeMap::new();
    let mut key = String::new();
    let clean = |v: &str| v.split(" #").next().unwrap_or("").trim().trim_matches(['\'', '"']).to_string();
    for l in s.trim_start_matches('\u{feff}').lines() {
        let t = l.trim();
        if t.is_empty() || t.starts_with('#') { continue; }
        if !l.starts_with([' ', '\t', '-']) {
            let Some((k, v)) = l.split_once(':') else { continue };
            key = clean(k);
            let v = clean(v);
            if let Some(i) = v.strip_prefix('[') {
                lists.insert(key.clone(), i.trim_end_matches(']').split(',').map(clean).filter(|x| !x.is_empty()).collect());
                continue;
            }
            match key.as_str() { "name" => y.name = v, "version" => y.version = v, "main" => y.main = v, "loader" | "bootstrapper" => y.paper_code = true, _ => {} }
        } else if let Some(v) = t.strip_prefix('-') {
            lists.entry(key.clone()).or_default().push(clean(v));
        }
    }
    y.depend = lists.remove("depend").unwrap_or_default();
    y.libraries = lists.remove("libraries").unwrap_or_default();
    y
}

/// All classes of an archive or of a directory, for the platform index.
pub fn index(path: &Path, into: &mut BTreeMap<String, Class>) -> Result<(), String> {
    if path.is_dir() {
        for e in std::fs::read_dir(path).map_err(|e| e.to_string())?.flatten() {
            let p = e.path();
            if p.is_dir() || p.extension().is_some_and(|x| x == "jar" || x == "class") { index(&p, into)?; }
        }
        return Ok(());
    }
    if path.extension().is_some_and(|x| x == "class") {
        if let Some(c) = std::fs::read(path).ok().and_then(|b| parse(&b)) { into.entry(c.name.clone()).or_insert(c); }
        return Ok(());
    }
    let mut z = zip::ZipArchive::new(std::fs::File::open(path).map_err(|e| e.to_string())?).map_err(|e| e.to_string())?;
    for i in 0..z.len() {
        let mut e = z.by_index(i).map_err(|e| e.to_string())?;
        if !e.name().ends_with(".class") || e.name().starts_with("META-INF/") { continue; }
        let mut b = vec![];
        e.read_to_end(&mut b).map_err(|e| e.to_string())?;
        if let Some(c) = parse(&b) { into.entry(c.name.clone()).or_insert(c); }
    }
    Ok(())
}
