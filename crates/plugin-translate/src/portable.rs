//! Internal worker. Paths are fixed by the bubblewrap mount namespace.
use crate::{build, jar};
use serde_json::json;
use std::{fs, path::Path};

pub fn run(files: &[String]) -> Result<(), String> {
    let mut plugins: Vec<jar::Jar> = Vec::new();
    for file in files {
        let plugin = match jar::open(file, Path::new(file)) {
            Ok(j) => j,
            Err(reason) => return refuse(&reason),
        };
        if plugins.iter().any(|j| j.yml.name.eq_ignore_ascii_case(&plugin.yml.name)) {
            return refuse("A plugin was supplied twice.");
        }
        plugins.push(plugin);
    }
    let y = &plugins[0].yml;
    fs::write("/work/info.json", json!({
        "name": y.name, "version": y.version, "license": y.license,
        "mc_translate_version": env!("CARGO_PKG_VERSION")
    }).to_string()).map_err(|e| e.to_string())?;
    let ordered = build::by_need(&plugins.iter().collect::<Vec<_>>());
    for (index, plugin) in ordered.iter().enumerate() {
        for dep in &plugin.yml.depend {
            if !ordered[..index].iter().any(|j| j.yml.name.eq_ignore_ascii_case(dep)) {
                return refuse(&format!("Missing or circular plugin dependency: {dep}"));
            }
        }
    }
    build::isolated(&ordered, Path::new("/kit"), Path::new("/work/build"))?;
    Ok(())
}

fn refuse(reason: &str) -> Result<(), String> {
    fs::write("/work/refusal", reason.chars().take(240).collect::<String>())
        .map_err(|e| e.to_string())?;
    std::process::exit(3)
}
