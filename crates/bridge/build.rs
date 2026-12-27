use std::{env, fs, path::PathBuf};

fn pascal(name: &str) -> String {
    name.split('-')
        .map(|s| s[..1].to_uppercase() + &s[1..])
        .collect()
}

// Keep registry lookups exhaustive when the host updates its WIT.
fn main() {
    let mut code = String::new();
    for (module, kind) in [
        ("world", "dye-color"),
        ("entity-types", "entity-type"),
        ("attributes", "attribute"),
        ("status-effect", "status-effect-type"),
        ("biomes", "biome"),
        ("game-rules", "game-rule"),
        ("particles", "particle"),
        ("data-components", "data-component"),
    ] {
        let path = format!("wit/{module}.wit");
        println!("cargo:rerun-if-changed={path}");
        let wit = fs::read_to_string(path).unwrap();
        let body = wit
            .split_once(&format!("enum {kind} {{"))
            .unwrap()
            .1
            .split_once('}')
            .unwrap()
            .0;
        let ty = pascal(kind);
        let fun = kind.replace('-', "_");
        code += &format!(
            "fn {fun}(key:&str)->Option<crate::api::pumpkin::plugin::{}::{ty}>{{ use crate::api::pumpkin::plugin::{}::{ty}::*; match key.trim_start_matches(\"minecraft:\"){{",
            module.replace('-', "_"),
            module.replace('-', "_")
        );
        for name in body
            .split(',')
            .map(|s| s.trim().trim_start_matches('%'))
            .filter(|s| !s.is_empty())
        {
            code += &format!("\"{}\"=>Some({}),", name.replace('-', "_"), pascal(name));
        }
        code += "_=>None}}\n";
    }
    fs::write(
        PathBuf::from(env::var_os("OUT_DIR").unwrap()).join("keys.rs"),
        code,
    )
    .unwrap();
}
