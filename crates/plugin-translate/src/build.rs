//! Turns accepted plugins into one native program. The plugin code is read by the compiler, never run here.
use crate::jar::Jar;
use sha2::{Digest, Sha256};
use std::{
    collections::BTreeMap,
    fs,
    path::{Path, PathBuf},
    process::{Command, Stdio},
    time::Instant,
};

/// `program` is alone in its folder with the libraries of the runtime it opens (pictures, fonts).
pub struct Built { pub program: PathBuf, pub seconds: f32, pub size: u64 }

/// Files that define a build, in the installation folder: our classes, libraries, tools, adapters, what rehearsals recorded.
pub const KIT: [&str; 6] = ["shim", "libs", "meta", "prep", "adapters", "captured"];

/// A command of the compiler's kit: own user, no network, no view of the rest of the machine, bounded memory and time.
fn confined(program: &Path, args: &[String], out: &Path, memory: &str, log: &fs::File) -> Result<Command, String> {
    let io = |e: std::io::Error| e.to_string();
    fs::create_dir_all(out).map_err(io)?;
    fs::set_permissions(out, std::os::unix::fs::PermissionsExt::from_mode(0o1777)).map_err(io)?;
    let mut c = Command::new("systemd-run");
    c.args(["--pipe", "--wait", "--quiet", "--collect"]);
    for p in ["DynamicUser=yes", "PrivateNetwork=yes", "PrivateDevices=yes", "PrivateTmp=yes", "ProtectSystem=strict", "ProtectHome=yes", "ProtectProc=invisible", "ProtectKernelTunables=yes", "ProtectControlGroups=yes",
        "NoNewPrivileges=yes", "CapabilityBoundingSet=", "RestrictAddressFamilies=AF_UNIX", "MemorySwapMax=0", "TasksMax=512", "Nice=19", "LimitFSIZE=1G", "Environment=PATH=/usr/bin:/bin HOME=/tmp"] {
        c.arg("-p").arg(p);
    }
    // 40 minutes are enough for a machine of its own, not for a slowed one.
    let seconds: u32 = std::env::var("PLUGIN_TRANSLATE_SECONDS").ok().and_then(|s| s.parse().ok()).unwrap_or(2400);
    c.arg("-p").arg(format!("RuntimeMaxSec={seconds}"));
    if let Ok(cpus) = std::env::var("PLUGIN_TRANSLATE_CPUS") { c.arg("-p").arg(format!("AllowedCPUs={cpus}")); }
    c.arg("-p").arg("Nice=19").arg("-p").arg(format!("MemoryMax={memory}")).arg("-p").arg(format!("ReadWritePaths={}", out.display())).arg("-p").arg(format!("WorkingDirectory={}", out.display()));
    c.arg("--").arg(program).args(args).stdin(Stdio::null()).stdout(log.try_clone().map_err(io)?).stderr(log.try_clone().map_err(io)?);
    Ok(c)
}

fn jars_of(d: &Path) -> Result<Vec<PathBuf>, String> {
    let mut l: Vec<_> = fs::read_dir(d).map_err(|e| format!("{}: {e}", d.display()))?.flatten().map(|e| e.path()).filter(|p| p.extension().is_some_and(|x| x == "jar")).collect();
    l.sort();
    Ok(l)
}
fn path_list(l: &[PathBuf]) -> String { l.iter().map(|p| p.display().to_string()).collect::<Vec<_>>().join(":") }

pub fn build(jars: &[&Jar], home: &Path, work: &Path, progress: &mut dyn FnMut(&str)) -> Result<Built, String> {
    compile(jars, home, work, progress, confined)
}

// Only the portable worker runs inside an existing network and filesystem sandbox.
#[cfg(feature = "portable")]
pub fn isolated(jars: &[&Jar], home: &Path, work: &Path) -> Result<Built, String> {
    compile(jars, home, work, &mut |_| {}, |program, args, out, _, log| {
        let io = |e: std::io::Error| e.to_string();
        fs::create_dir_all(out).map_err(io)?;
        let mut cmd = if program.ends_with("bin/native-image") && std::env::var_os("MC_TRANSLATE_RLIMIT").is_some() {
            Command::new("/kit/native-image-jvm")
        } else {
            Command::new(program)
        };
        if program.ends_with("bin/java") {
            cmd.arg("-Dnativehost.originals=/inputs");
        }
        cmd.args(args).current_dir(out).stdin(Stdio::null())
            .stdout(log.try_clone().map_err(io)?).stderr(log.try_clone().map_err(io)?);
        Ok(cmd)
    })
}

type Launcher = fn(&Path, &[String], &Path, &str, &fs::File) -> Result<Command, String>;

fn compile(jars: &[&Jar], home: &Path, work: &Path, progress: &mut dyn FnMut(&str), confined: Launcher) -> Result<Built, String> {
    let t = Instant::now();
    let io = |e: std::io::Error| e.to_string();
    let _ = fs::remove_dir_all(work);
    fs::create_dir_all(work).map_err(io)?;
    let log = fs::File::create(work.join("build.log")).map_err(io)?;
    let first = |what: &str| {
        let l = fs::read_to_string(work.join("build.log")).unwrap_or_default();
        l.lines().find(|l| l.contains("Error:") || l.contains("error:") || l.contains("Exception:")).unwrap_or(what).trim().chars().take(400).collect::<String>()
    };
    let jdk = fs::canonicalize(home.join("jdk")).map_err(io)?;
    let mut cp = vec![home.join("shim")];
    cp.extend(jars_of(&home.join("libs"))?);
    // The compiler's own view of the plugins: see tools/prep/Prep.java.
    let ready = work.join("ready");
    let mut args: Vec<String> = ["-Xmx3g", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1"].map(String::from).to_vec();
    args.push(format!("-Dadapters={}", home.join("adapters").display()));
    args.extend(["-cp".into(), format!("{}:{}", home.join("prep").display(), path_list(&cp)), "Prep".into(), path_list(&cp)]);
    for p in [home.join("shim/nativehost-renames.txt"), ready.clone(), home.join("captured")] { args.push(p.display().to_string()); }
    args.extend(jars.iter().map(|j| j.path.display().to_string()));
    if !confined(&jdk.join("bin/java"), &args, &ready, "4G", &log)?.status().map_err(io)?.success() { return Err(first("the plugins could not be read")); }
    cp.extend(jars_of(&ready)?);
    let mut args: Vec<String> = [
        "-march=x86-64-v2", "--gc=serial", "--enable-url-protocols=http,https,jar", "-H:+UnlockExperimentalVMOptions", "-H:+AddAllCharsets",
        "--add-opens=java.base/java.net=ALL-UNNAMED", "--add-opens=java.base/java.lang=ALL-UNNAMED",
    ].map(String::from).to_vec();
    args.push(format!("-O{}", std::env::var("PLUGIN_TRANSLATE_OPT").unwrap_or_else(|_| "1".into())));
    // GiB for the compiler: enough for some fifteen plugins; the largest one, Geyser, wants more by itself.
    let memory: u32 = std::env::var("PLUGIN_TRANSLATE_MEMORY").ok().and_then(|m| m.parse().ok()).unwrap_or(14);
    args.push(format!("-J-Xmx{memory}g"));
    if let Ok(n) = std::env::var("PLUGIN_TRANSLATE_JOBS") { args.push(format!("--parallelism={n}")); }
    args.push(format!("-H:ConfigurationFileDirectories={},{}", home.join("meta").display(), ready.display()));
    args.extend(["-cp".into(), path_list(&cp), "nativehost.Main".into(), "program".into()]);
    let out = work.join("out");
    let mut c = confined(&jdk.join("bin/native-image"), &args, &out, &format!("{}G", memory + 2), &log)?;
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
    if !status.success() || !program.exists() { return Err(first("the compiler stopped")); }
    Ok(Built { size: fs::metadata(&program).map_err(io)?.len(), program, seconds: t.elapsed().as_secs_f32() })
}

/// The runtime's libraries beside a program, the desktop one excepted: there is no screen.
pub fn libraries(program: &Path) -> Vec<PathBuf> {
    let mut l: Vec<_> = program.parent().and_then(|d| fs::read_dir(d).ok()).into_iter().flatten().flatten().map(|e| e.path())
        .filter(|p| p.extension().is_some_and(|x| x == "so") && !p.ends_with("libawt_xawt.so")).collect();
    l.sort();
    l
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
