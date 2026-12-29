#[cfg(feature = "portable")]
mod portable;
mod build;
mod jar;
mod serve;

use std::path::PathBuf;

const USAGE: &str = "usage:
  plugin-translate build OUT_DIR PLUGIN.jar...    one native program from these plugins
  plugin-translate serve SOCKET WORK_DIR          translation service";

fn main() {
    let a: Vec<String> = std::env::args().skip(1).collect();
    if let Err(e) = run(&a) { eprintln!("{e}"); std::process::exit(2); }
}

/// Where the server side classes, libraries and tools are installed.
fn service(work: &str) -> Result<serve::Service, String> {
    let home = std::env::var_os("PLUGIN_TRANSLATE_HOME").map_or_else(|| "/opt/plugin-translate".into(), PathBuf::from);
    Ok(serve::Service { kit: serve::kit(&home)?, home, work: std::path::absolute(work).map_err(|e| e.to_string())?, queue: Default::default() })
}

fn run(a: &[String]) -> Result<(), String> {
    match a {
        #[cfg(feature = "portable")]
        [cmd, files @ ..] if cmd == "isolated-worker" && !files.is_empty() => portable::run(files),
        [c, socket, work] if c == "serve" => Box::leak(Box::new(service(work)?)).run(socket.as_ref()),
        [c, work, files @ ..] if c == "build" && !files.is_empty() => {
            let s = service(work)?;
            let files: Vec<_> = files.iter().map(|f| Ok((f.clone(), std::path::absolute(f)?))).collect::<std::io::Result<_>>().map_err(|e| e.to_string())?;
            let o = s.translate(&files, &s.work.join("build"), &mut |m| eprintln!("{m}"))?;
            for (f, why) in &o.refused { println!("refused {f}: {why}"); }
            for (f, what) in &o.notes { println!("translated {f}: {what}"); }
            if let Some(b) = o.built { println!("{} ({} MiB, {:.0} s)", b.program.display(), b.size >> 20, b.seconds); }
            Ok(())
        }
        _ => Err(USAGE.into()),
    }
}
