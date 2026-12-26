//! Turns accepted plugins into one native program. The plugin code is read by the compiler, never run here.
use crate::jar::Jar;
use serde_json::{Value, json};
use sha2::{Digest, Sha256};
use std::{
    collections::{BTreeMap, BTreeSet},
    fs,
    io::Write,
    path::{Path, PathBuf},
    process::{Command, Stdio},
    time::Instant,
};

/// Reflection and resources of the plugins, in the compiler's format. Bukkit creates plugins, listeners and
/// serialized objects by name, and the event methods are found by reflection.
fn metadata(jars: &[&Jar], events: &BTreeSet<String>) -> Value {
    let mut types = vec![];
    for j in jars {
        for c in j.classes.values() {
            // Reading a class whose parent is absent breaks nothing at run time, but its members cannot be listed.
            types.push(json!({
                "type": c.name.replace('/', "."), "allDeclaredConstructors": true, "allDeclaredMethods": true, "allDeclaredFields": true, "allPublicMethods": true,
                "unsafeAllocated": c.access & 0x600 == 0
            }));
        }
    }
    for e in events { types.push(json!({"type": e.replace('/', "."), "methods": [{"name": "getHandlerList", "parameterTypes": []}]})); }
    json!({"reflection": types})
}

/// A copy with classes and resources only: no build options, no signatures, no nested build hints.
/// Libraries the original server also provides: its copy replaces that of the plugin.
const SHARED: [&str; 2] = ["org/slf4j/", "org/sqlite/"];
fn shared(class: &str) -> bool { SHARED.iter().any(|p| class.starts_with(p)) }

/// The compiler reads class files up to this version. Later ones only differ by their number so far.
const CLASS_VERSION: u8 = 69;

fn clean(j: &Jar, to: &Path) -> Result<(), String> {
    let mut z = zip::ZipWriter::new(fs::File::create(to).map_err(|e| e.to_string())?);
    let o = zip::write::SimpleFileOptions::default().compression_method(zip::CompressionMethod::Stored);
    for (n, b) in j.class_bytes.iter().filter(|(n, _)| !shared(n)).map(|(n, b)| (format!("{n}.class"), b)).chain(j.resources.iter().filter(|(n, _)| n.starts_with("META-INF/services/")).map(|(n, b)| (n.clone(), b))) {
        z.start_file(n, o).map_err(|e| e.to_string())?;
        if b.starts_with(&[0xca, 0xfe, 0xba, 0xbe]) && b.len() > 8 && (b[6], b[7]) > (0, CLASS_VERSION) {
            z.write_all(&[&b[..6], &[0, CLASS_VERSION], &b[8..]].concat()).map_err(|e| e.to_string())?;
        } else {
            z.write_all(b).map_err(|e| e.to_string())?;
        }
    }
    z.finish().map_err(|e| e.to_string())?;
    Ok(())
}

/// Same class name with other content in two plugins: one program cannot hold both.
pub fn clash<'a>(j: &Jar, taken: &'a [&Jar], platform: impl Fn(&str) -> bool) -> Option<(String, Option<&'a str>)> {
    for (n, b) in &j.class_bytes {
        if shared(n) { continue; }
        if platform(n) { return Some((n.replace('/', "."), None)); }
        if let Some(o) = taken.iter().find(|o| o.class_bytes.get(n).is_some_and(|x| x != b)) { return Some((n.replace('/', "."), Some(&o.yml.name))); }
    }
    None
}

pub struct Built { pub program: PathBuf, pub seconds: f32, pub size: u64 }

pub fn build(jars: &[&Jar], events: &BTreeSet<String>, home: &Path, work: &Path, progress: &mut dyn FnMut(&str)) -> Result<Built, String> {
    let t = Instant::now();
    let io = |e: std::io::Error| e.to_string();
    let _ = fs::remove_dir_all(work);
    fs::create_dir_all(work.join("meta")).map_err(io)?;
    fs::create_dir_all(work.join("out")).map_err(io)?;
    let mut cp = vec![home.join("shim")];
    let mut libs: Vec<_> = fs::read_dir(home.join("libs")).map_err(io)?.flatten().map(|e| e.path()).collect();
    libs.sort();
    cp.extend(libs);
    for (i, j) in jars.iter().enumerate() {
        let p = work.join(format!("p{i}.jar"));
        clean(j, &p)?;
        cp.push(p);
    }
    fs::write(work.join("meta/reachability-metadata.json"), metadata(jars, events).to_string()).map_err(io)?;
    let cp = cp.iter().map(|p| p.display().to_string()).collect::<Vec<_>>().join(":");
    let mut args: Vec<String> = [
        "-march=x86-64-v2", "--gc=serial", "--enable-url-protocols=http,https,jar", "-H:+UnlockExperimentalVMOptions", "-J-Xmx9g",
    ].map(String::from).to_vec();
    args.push(format!("-O{}", std::env::var("PLUGIN_TRANSLATE_OPT").unwrap_or_else(|_| "1".into())));
    if let Ok(n) = std::env::var("PLUGIN_TRANSLATE_JOBS") { args.push(format!("--parallelism={n}")); }
    args.push(format!("-H:ConfigurationFileDirectories={},{}", home.join("meta").display(), work.join("meta").display()));
    args.extend(["-cp".into(), cp, "nativehost.Main".into(), "program".into()]);
    let jdk = fs::canonicalize(home.join("jdk")).map_err(io)?;
    let log = fs::File::create(work.join("build.log")).map_err(io)?;
    // Own user, no network, no view of the rest of the machine, bounded memory and time.
    let mut c = Command::new("systemd-run");
    c.args(["--pipe", "--wait", "--quiet", "--collect"]);
    for p in ["DynamicUser=yes", "PrivateNetwork=yes", "PrivateDevices=yes", "PrivateTmp=yes", "ProtectSystem=strict", "ProtectHome=yes", "ProtectProc=invisible", "ProtectKernelTunables=yes", "ProtectControlGroups=yes",
        "NoNewPrivileges=yes", "CapabilityBoundingSet=", "RestrictAddressFamilies=AF_UNIX", "MemoryMax=11G", "MemorySwapMax=0", "TasksMax=512", "RuntimeMaxSec=1500", "Nice=19", "LimitFSIZE=1G", "Environment=PATH=/usr/bin:/bin HOME=/tmp"] {
        c.arg("-p").arg(p);
    }
    if let Ok(cpus) = std::env::var("PLUGIN_TRANSLATE_CPUS") { c.arg("-p").arg(format!("AllowedCPUs={cpus}")); }
    let out = work.join("out");
    std::os::unix::fs::chown(&out, Some(0), Some(0)).ok();
    fs::set_permissions(&out, std::os::unix::fs::PermissionsExt::from_mode(0o1777)).map_err(io)?;
    c.arg("-p").arg(format!("ReadWritePaths={}", out.display())).arg("-p").arg(format!("WorkingDirectory={}", out.display()));
    c.arg("--").arg(jdk.join("bin/native-image")).args(&args).stdin(Stdio::null()).stdout(log.try_clone().map_err(io)?).stderr(log);
    let mut child = c.spawn().map_err(io)?;
    let mut said = 0;
    let status = loop {
        if let Some(s) = child.try_wait().map_err(io)? { break s; }
        std::thread::sleep(std::time::Duration::from_millis(500));
        // Lines such as "[3/8] Building universe..."
        let l = fs::read_to_string(work.join("build.log")).unwrap_or_default();
        let n = (1..=8).rev().find(|n| l.contains(&format!("[{n}/8]"))).unwrap_or(0);
        if n > said { said = n; progress(&format!("Preparing plugins: step {n} of 8")); }
    };
    let program = out.join("program");
    if !status.success() || !program.exists() {
        let l = fs::read_to_string(work.join("build.log")).unwrap_or_default();
        let e = l.lines().find(|l| l.contains("Error:") || l.contains("error:")).unwrap_or("the compiler stopped");
        return Err(e.trim().chars().take(400).collect());
    }
    Ok(Built { size: fs::metadata(&program).map_err(io)?.len(), program, seconds: t.elapsed().as_secs_f32() })
}

pub fn sum(b: &[u8]) -> String { Sha256::digest(b).iter().map(|x| format!("{x:02x}")).collect() }

/// Plugins in an order where each one's needs come before it.
pub fn by_need<'a>(jars: &[&'a Jar]) -> Vec<&'a Jar> {
    let mut left: BTreeMap<String, &Jar> = jars.iter().map(|j| (j.yml.name.to_lowercase(), *j)).collect();
    let mut out: Vec<&Jar> = vec![];
    while !left.is_empty() {
        let next = left.iter().find(|(_, j)| !j.yml.depend.iter().any(|d| left.contains_key(&d.to_lowercase()))).or_else(|| left.iter().next()).map(|(k, _)| k.clone()).unwrap();
        out.push(left.remove(&next).unwrap());
    }
    out
}
