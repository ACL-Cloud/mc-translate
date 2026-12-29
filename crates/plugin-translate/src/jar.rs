//! Opens a plugin archive with bounds, and reads its description.
use std::{
    collections::{BTreeMap, BTreeSet},
    io::Read,
    path::{Path, PathBuf},
};

const MAX_FILES: usize = 60_000;
const MAX_TOTAL: u64 = 512 << 20;

pub struct Jar {
    /// Name the customer gave it.
    pub name: String,
    pub path: PathBuf,
    /// Content of the file.
    pub sum: String,
    pub yml: Yml,
}

/// The part of plugin.yml that matters here.
#[derive(Default, Clone, Debug)]
pub struct Yml {
    pub name: String,
    pub version: String,
    pub main: String,
    pub license: Option<String>,
    pub depend: Vec<String>,
}

/// Checks a jar with bounds before anything else opens it.
pub fn open(name: &str, path: &Path) -> Result<Jar, String> {
    let data = std::fs::read(path).map_err(|e| e.to_string())?;
    let mut z = zip::ZipArchive::new(std::io::Cursor::new(&data)).map_err(|_| "this file is not a readable jar")?;
    if z.len() > MAX_FILES { return Err("too many files in the jar".into()); }
    let (mut left, mut names, mut raw) = (MAX_TOTAL, BTreeSet::new(), BTreeMap::new());
    for i in 0..z.len() {
        let mut e = z.by_index(i).map_err(|e| format!("damaged jar: {e}"))?;
        if e.is_dir() { continue; }
        let name = e.name().to_string();
        if name.starts_with('/') || name.split(['/', '\\']).any(|p| p == "..") { return Err(format!("unsafe path in the jar: {name}")); }
        let size = if name.ends_with(".yml") && !name.contains('/') {
            let mut b = vec![];
            e.take(left + 1).read_to_end(&mut b).map_err(|e| format!("damaged jar: {e}"))?;
            let n = b.len() as u64;
            raw.insert(name.clone(), b);
            n
        } else {
            std::io::copy(&mut Read::take(&mut e, left + 1), &mut std::io::sink()).map_err(|e| format!("damaged jar: {e}"))?
        };
        left = left.checked_sub(size).ok_or("the jar is too large once unpacked")?;
        names.insert(name);
    }
    let text = |n: &str| raw.get(n).map(|b| String::from_utf8_lossy(b).into_owned());
    let (plugin, paper) = (text("plugin.yml"), text("paper-plugin.yml"));
    if plugin.is_none() && paper.is_none() { return Err(kind_of(&names)); }
    // The original server prefers paper-plugin.yml, and plugin.yml may then only hold a stub.
    let yml = read_yml(paper.as_deref().or(plugin.as_deref()).unwrap_or(""));
    if yml.name.is_empty() || !yml.name.chars().all(|c| c.is_ascii_alphanumeric() || "_-. ".contains(c)) { return Err("plugin.yml has no valid name".into()); }
    if !names.contains(&format!("{}.class", yml.main.replace('.', "/"))) { return Err(format!("main class {} is not in the jar", yml.main)); }
    Ok(Jar { name: name.into(), path: path.into(), sum: crate::build::sum(&data), yml })
}

fn kind_of(raw: &BTreeSet<String>) -> String {
    for (f, k) in [("fabric.mod.json", "a Fabric mod"), ("quilt.mod.json", "a Quilt mod"), ("META-INF/neoforge.mods.toml", "a NeoForge mod"), ("META-INF/mods.toml", "a Forge mod"),
        ("mcmod.info", "an old Forge mod"), ("velocity-plugin.json", "a Velocity proxy plugin"), ("bungee.yml", "a BungeeCord proxy plugin")] {
        if raw.contains(f) { return format!("this is {k}, not a Bukkit plugin"); }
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
            match key.as_str() { "name" => y.name = v, "version" => y.version = v, "main" => y.main = v, "license" | "licence" => y.license = Some(v), _ => {} }
        } else if let Some(v) = t.strip_prefix('-') {
            lists.entry(key.clone()).or_default().push(clean(v));
        }
    }
    y.depend = lists.remove("depend").unwrap_or_default();
    y
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn plugin_metadata() {
        let y = read_yml("name: Home\nversion: '1.2'\nlicense: MIT\ndepend: [Vault, Extra]\n");
        assert_eq!(y.name, "Home");
        assert_eq!(y.version, "1.2");
        assert_eq!(y.license.as_deref(), Some("MIT"));
        assert_eq!(y.depend, ["Vault", "Extra"]);
        assert!(read_yml("name: Other").license.is_none());
    }
}
