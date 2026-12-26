mod analyse;
mod build;
mod class;
mod jar;
mod serve;

use analyse::Platform;
use std::path::PathBuf;

/// Where the server side classes and libraries are installed.
fn home() -> PathBuf { std::env::var_os("PLUGIN_TRANSLATE_HOME").map_or_else(|| "/opt/plugin-translate".into(), Into::into) }

fn main() {
    let a: Vec<String> = std::env::args().skip(1).collect();
    if let Err(e) = run(&a) { eprintln!("{e}"); std::process::exit(2); }
}

const USAGE: &str = "usage:
  plugin-translate [--json] PLUGIN.jar...         compatibility report
  plugin-translate build OUT_DIR PLUGIN.jar...    report, then one native program
  plugin-translate serve SOCKET WORK_DIR          translation service";

fn run(a: &[String]) -> Result<(), String> {
    let json = a.iter().any(|x| x == "--json");
    let words: Vec<&String> = a.iter().filter(|x| !x.starts_with("--")).collect();
    let platform = || Platform::load(&home().join("shim"), &home().join("libs"));
    match words.first().map(|s| s.as_str()) {
        None => Err(USAGE.into()),
        Some("serve") => {
            let [_, socket, work] = words[..] else { return Err(USAGE.into()) };
            let s = Box::leak(Box::new(serve::Service { platform: platform()?, home: home(), work: work.into(), queue: Default::default(), kit: serve::kit(&home())? }));
            s.run(socket.as_ref())
        }
        Some("build") if words.len() > 2 => {
            let s = serve::Service { platform: platform()?, home: home(), work: words[1].into(), queue: Default::default(), kit: serve::kit(&home())? };
            let files: Vec<_> = words[2..].iter().map(|f| (f.to_string(), PathBuf::from(f))).collect();
            let o = s.translate(&files, &s.work.join("build"), &mut |m| eprintln!("{m}"))?;
            for (f, why) in &o.refused { println!("refused {f}: {why}"); }
            for f in &o.accepted { println!("translated {f}"); }
            if let Some(b) = o.built { println!("{} ({} MiB, {:.0} s)", b.program.display(), b.size >> 20, b.seconds); }
            Ok(())
        }
        Some("build") => Err(USAGE.into()),
        Some(_) => report(&words, json, &platform()?),
    }
}

fn report(files: &[&String], json: bool, p: &Platform) -> Result<(), String> {
    let mut out = vec![];
    for f in files {
        let path = PathBuf::from(f);
        match jar::open(&path) {
            Ok(j) => {
                let r = analyse::analyse(&j, p, &[]);
                if json { out.push(serde_json::to_value(&r).unwrap()) } else { print!("{}", r.text()) }
            }
            Err(e) if json => out.push(serde_json::json!({"file": f, "verdict": "refused", "reason": e})),
            Err(e) => println!("{f}\n  verdict: refused\n  reason: {e}"),
        }
    }
    if json { println!("{}", serde_json::to_string_pretty(&out).unwrap()); }
    Ok(())
}
