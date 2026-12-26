//! Translation service: receives the plugins of a server, answers with refusals and one program. One build at a time.
use crate::{
    analyse::{Platform, Verdict, analyse},
    build, jar,
};
use std::{
    collections::BTreeSet,
    fs,
    io::{BufRead, BufReader, Read, Write},
    os::unix::net::UnixListener,
    path::{Path, PathBuf},
    sync::Mutex,
    time::Duration,
};

const MAX_PLUGINS: usize = 100;
const MAX_JAR: u64 = 64 << 20;

pub struct Service { pub platform: Platform, pub home: PathBuf, pub work: PathBuf, pub queue: Mutex<()>, pub kit: String }

/// Identity of everything we add to the plugins: a build is only reused with the same.
pub fn kit(home: &Path) -> Result<String, String> {
    fn add(d: &Path, all: &mut String) -> std::io::Result<()> {
        let mut l: Vec<_> = fs::read_dir(d)?.collect::<Result<_, _>>()?;
        l.sort_by_key(|e| e.file_name());
        for e in l {
            let p = e.path();
            if p.is_dir() { add(&p, all)?; } else { *all += &format!("{} {}\n", p.display(), build::sum(&fs::read(&p)?)); }
        }
        Ok(())
    }
    let mut all = env!("CARGO_PKG_VERSION").to_string();
    for d in ["shim", "libs", "meta"] { add(&home.join(d), &mut all).map_err(|e| format!("{d}: {e}"))?; }
    Ok(build::sum(all.as_bytes()))
}

pub struct Outcome { pub accepted: Vec<String>, pub refused: Vec<(String, String)>, pub built: Option<build::Built> }

impl Service {
    /// `files` are jars in one private folder; names are those of the customer.
    pub fn translate(&self, files: &[(String, PathBuf)], work: &Path, progress: &mut dyn FnMut(&str)) -> Result<Outcome, String> {
        let (mut refused, mut open) = (vec![], vec![]);
        for (name, path) in files {
            match jar::open(path) { Ok(j) => open.push((name.clone(), j)), Err(e) => refused.push((name.clone(), e)) }
        }
        let mut keep: Vec<&jar::Jar> = vec![];
        let all: Vec<&jar::Jar> = open.iter().map(|x| &x.1).collect();
        let mut events = BTreeSet::new();
        for j in build::by_need(&all) {
            let name = || open.iter().find(|x| std::ptr::eq(&x.1, j)).unwrap().0.clone();
            if keep.iter().any(|k| k.yml.name.eq_ignore_ascii_case(&j.yml.name)) { refused.push((name(), format!("another file already contains {}", j.yml.name))); continue; }
            let r = analyse(j, &self.platform, &keep);
            if r.verdict == Verdict::Refused { refused.push((name(), r.reason.unwrap_or_default())); continue; }
            if let Some((c, with)) = build::clash(j, &keep, |c| self.platform.has(c)) {
                refused.push((name(), with.map_or_else(|| format!("it contains its own copy of a server library ({c})"), |w| format!("it and {w} contain different versions of {c}"))));
                continue;
            }
            for k in j.classes.values() { for m in &k.methods { if m.annotations.iter().any(|a| a == "org/bukkit/event/EventHandler") { events.extend(crate::class::types(&m.desc).next().map(str::to_string)); } } }
            keep.push(j);
        }
        events.extend(self.platform.events().cloned());
        let built = if keep.is_empty() { None } else {
            let _one = self.queue.lock().unwrap_or_else(|e| e.into_inner());
            // Same plugins, same translation: one build serves every server which supplies these files.
            let mut key = self.kit.clone();
            for j in &keep {
                let path = &files.iter().find(|f| open.iter().any(|o| o.0 == f.0 && std::ptr::eq(&o.1, *j))).ok_or("lost file")?.1;
                key += &build::sum(&fs::read(path).map_err(|e| e.to_string())?);
            }
            let cached = self.work.join("cache").join(build::sum(key.as_bytes()));
            if let Ok(m) = fs::metadata(&cached) { Some(build::Built { program: cached, seconds: 0.0, size: m.len() }) } else {
                let b = build::build(&keep, &events, &self.home, work, progress)?;
                fs::create_dir_all(self.work.join("cache")).and_then(|()| fs::copy(&b.program, cached.with_extension("part"))).and_then(|_| fs::rename(cached.with_extension("part"), &cached)).map_err(|e| e.to_string())?;
                Some(b)
            }
        };
        let accepted = keep.iter().map(|j| open.iter().find(|x| std::ptr::eq(&x.1, *j)).unwrap().0.clone()).collect();
        Ok(Outcome { accepted, refused, built })
    }

    fn answer(&self, s: std::os::unix::net::UnixStream, n: u64) -> Result<(), String> {
        let io = |e: std::io::Error| e.to_string();
        s.set_read_timeout(Some(Duration::from_secs(60))).map_err(io)?;
        let mut out = s.try_clone().map_err(io)?;
        let mut r = BufReader::new(s);
        let line = |r: &mut BufReader<_>| -> Result<String, String> {
            let mut l = String::new();
            Read::take(r.by_ref(), 1024).read_line(&mut l).map_err(io)?;
            Ok(l.trim_end().to_string())
        };
        let count: usize = line(&mut r)?.strip_prefix("translate ").and_then(|n| n.parse().ok()).filter(|n| *n <= MAX_PLUGINS).ok_or("bad request")?;
        let dir = self.work.join(format!("job{n}"));
        let _ = fs::remove_dir_all(&dir);
        fs::create_dir_all(dir.join("in")).map_err(io)?;
        let mut files = vec![];
        for i in 0..count {
            let l = line(&mut r)?;
            let (size, name) = l.split_once('\t').ok_or("bad request")?;
            let size: u64 = size.parse().ok().filter(|s| *s <= MAX_JAR).ok_or("a plugin is too large")?;
            // The customer's file name is only shown, never used as a path.
            let p = dir.join(format!("in/{i}.jar"));
            let got = std::io::copy(&mut Read::take(r.by_ref(), size), &mut fs::File::create(&p).map_err(io)?).map_err(io)?;
            if got != size { return Err("request cut".into()); }
            files.push((name.replace(['\t', '\n'], " "), p));
        }
        let mut say = out.try_clone().map_err(io)?;
        let result = self.translate(&files, &dir.join("build"), &mut |m| { let _ = writeln!(say, "progress\t{m}"); });
        match result {
            Err(e) => { writeln!(out, "error\t{e}").map_err(io)?; }
            Ok(o) => {
                for a in &o.accepted { writeln!(out, "accepted\t{a}").map_err(io)?; }
                for (f, why) in &o.refused { writeln!(out, "refused\t{f}\t{why}").map_err(io)?; }
                if let Some(b) = o.built {
                    println!("job {n}: {} plugin(s) in {:.0} s, {} MiB", o.accepted.len(), b.seconds, b.size >> 20);
                    let data = fs::read(&b.program).map_err(io)?;
                    writeln!(out, "program\t{}\t{}", data.len(), build::sum(&data)).map_err(io)?;
                    out.write_all(&data).map_err(io)?;
                }
                writeln!(out, "end").map_err(io)?;
            }
        }
        if std::env::var_os("PLUGIN_TRANSLATE_KEEP").is_none() { let _ = fs::remove_dir_all(&dir); }
        Ok(())
    }

    pub fn run(&'static self, socket: &Path) -> Result<(), String> {
        let _ = fs::remove_file(socket);
        let l = UnixListener::bind(socket).map_err(|e| e.to_string())?;
        println!("listening on {}", socket.display());
        for (n, s) in l.incoming().enumerate() {
            let Ok(s) = s else { continue };
            std::thread::spawn(move || if let Err(e) = self.answer(s, n as u64) { eprintln!("job {n}: {e}"); });
        }
        Ok(())
    }
}
