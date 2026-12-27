//! Finds the plugins of the customer and the program made from them, asking the translation service once per change.
use sha2::{Digest, Sha256};
use std::{
    fs,
    io::{BufRead, BufReader, Read, Write},
    net::TcpStream,
    os::unix::{fs::PermissionsExt, net::UnixStream},
    path::{Path, PathBuf},
    time::Duration,
};

pub struct Ready {
    pub program: Option<PathBuf>,
    pub jars: Vec<PathBuf>,
    /// File name and reason.
    pub refused: Vec<(String, String)>,
    /// File name and what in-game comparisons said of it.
    pub notes: Vec<(String, String)>,
}

const MAX_JAR: u64 = 64 << 20;
const MAX_PROGRAM: u64 = 512 << 20;

trait Stream: Read + Write {}
impl<T: Read + Write> Stream for T {}

fn connect(address: &str) -> std::io::Result<Box<dyn Stream>> {
    let wait = Some(Duration::from_secs(1800));
    Ok(if let Some(p) = address.strip_prefix("unix:") {
        let s = UnixStream::connect(p)?;
        s.set_read_timeout(wait)?;
        Box::new(s)
    } else {
        let s = TcpStream::connect(address.trim_start_matches("tcp:"))?;
        s.set_read_timeout(wait)?;
        Box::new(s)
    })
}

fn hex(b: &[u8]) -> String { b.iter().map(|x| format!("{x:02x}")).collect() }

pub fn prepare(plugins: &Path) -> Result<Ready, String> {
    let mut jars: Vec<PathBuf> = fs::read_dir(plugins)
        .map_err(|e| e.to_string())?
        .filter_map(|e| Some(e.ok()?.path()))
        .filter(|p| p.is_file() && p.extension().is_some_and(|x| x.eq_ignore_ascii_case("jar")))
        .collect();
    jars.sort();
    if jars.is_empty() { return Ok(Ready { program: None, jars, refused: vec![], notes: vec![] }); }
    #[cfg(feature = "dev")]
    if let Ok(p) = std::env::var("PLUGIN_BRIDGE_DEV").or_else(|_| std::env::var("PLUGIN_BRIDGE_PROGRAM")) { return Ok(Ready { program: Some(p.into()), jars, refused: vec![], notes: vec![] }); }
    let mut files = Vec::new();
    for j in &jars {
        if fs::metadata(j).map_err(|e| e.to_string())?.len() > MAX_JAR { return Err(format!("{} is too large", j.display())); }
        files.push(fs::read(j).map_err(|e| format!("{}: {e}", j.display()))?);
    }
    let mut key = Sha256::new();
    key.update(env!("CARGO_PKG_VERSION"));
    for f in &files { key.update(Sha256::digest(f)); }
    let cache = plugins.join(".translated");
    let dir = cache.join(&hex(&key.finalize())[..32]);
    if !dir.join("done").exists() {
        crate::log(1, &format!("Preparing {} plugin(s) for this server. This happens once after each plugin change and can take a few minutes.", jars.len()));
        let address = std::env::var("PLUGIN_TRANSLATOR").ok().or_else(|| fs::read_to_string(cache.join("service")).ok()).map(|s| s.trim().to_string())
            .ok_or("no translation service is configured")?;
        fetch(&address, &jars, &files, &dir).map_err(|e| format!("translation service: {e}"))?;
        // Programs of earlier plugin sets.
        for old in fs::read_dir(&cache).into_iter().flatten().flatten() {
            if old.path() != dir && old.path().is_dir() { let _ = fs::remove_dir_all(old.path()); }
        }
    }
    let mut r = Ready { program: None, jars: vec![], refused: vec![], notes: vec![] };
    for l in fs::read_to_string(dir.join("done")).map_err(|e| e.to_string())?.lines() {
        let mut p = l.splitn(3, '\t');
        match (p.next(), p.next(), p.next()) {
            (Some("accepted"), Some(n), _) => r.jars.push(plugins.join(n)),
            (Some("refused"), Some(n), Some(why)) => r.refused.push((n.into(), why.into())),
            (Some("note"), Some(n), Some(what)) => r.notes.push((n.into(), what.into())),
            _ => {}
        }
    }
    r.program = Some(dir.join("program")).filter(|p| p.exists());
    Ok(r)
}

/// Sends the jars, then reads `accepted`, `refused`, `progress` lines, the program and the libraries it opens.
fn fetch(address: &str, jars: &[PathBuf], files: &[Vec<u8>], dir: &Path) -> Result<(), String> {
    let s = |e: std::io::Error| e.to_string();
    // The service may be restarting.
    let mut tries = 0;
    let mut c = loop {
        match connect(address) {
            Ok(c) => break c,
            Err(e) if tries >= 15 => return Err(format!("the translation service does not answer ({e})")),
            Err(_) => { tries += 1; std::thread::sleep(Duration::from_secs(1)); }
        }
    };
    writeln!(c, "translate {}", files.len()).map_err(s)?;
    for (j, f) in jars.iter().zip(files) {
        writeln!(c, "{}\t{}", f.len(), j.file_name().unwrap().to_string_lossy()).map_err(s)?;
        c.write_all(f).map_err(s)?;
    }
    c.flush().map_err(s)?;
    let mut r = BufReader::new(c);
    let mut done = String::new();
    let _ = fs::remove_dir_all(dir);
    fs::create_dir_all(dir).map_err(s)?;
    loop {
        let mut l = String::new();
        if r.by_ref().take(64 << 10).read_line(&mut l).map_err(s)? == 0 { return Err("connection closed".into()); }
        let l = l.trim_end();
        let (what, rest) = l.split_once('\t').unwrap_or((l, ""));
        match what {
            "accepted" | "refused" | "note" => { done += l; done.push('\n'); }
            "progress" => crate::log(1, rest),
            "error" => return Err(rest.into()),
            "file" => {
                let mut l = rest.splitn(3, '\t');
                let (Some(name), Some(size), Some(sum)) = (l.next(), l.next(), l.next()) else { return Err("bad answer".into()) };
                let library = name.strip_prefix("lib").and_then(|n| n.strip_suffix(".so")).is_some_and(|n| n.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_'));
                if name != "program" && !library { return Err("bad answer".into()); }
                let size: u64 = size.parse().map_err(|_| "bad size")?;
                if size > MAX_PROGRAM { return Err("program too large".into()); }
                let mut b = Vec::with_capacity(size as usize);
                r.by_ref().take(size).read_to_end(&mut b).map_err(s)?;
                if b.len() as u64 != size || hex(&Sha256::digest(&b)) != sum { return Err("damaged program".into()); }
                let p = dir.join(name);
                fs::write(&p, &b).map_err(s)?;
                fs::set_permissions(&p, fs::Permissions::from_mode(0o500)).map_err(s)?;
            }
            "end" => break,
            _ => return Err("bad answer".into()),
        }
    }
    fs::write(dir.join("done"), done).map_err(s)
}
