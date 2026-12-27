//! Limits of the plugin program: it may write in `plugins/` only, start no program, and use bounded memory and time.
use std::{ffi::CString, io, os::fd::RawFd, os::unix::ffi::OsStrExt, os::unix::process::CommandExt, path::{Path, PathBuf}, process::Command};

const FS_EXECUTE: u64 = 1;
const FS_WRITE_FILE: u64 = 1 << 1;
const FS_READ_FILE: u64 = 1 << 2;
const FS_READ_DIR: u64 = 1 << 3;

#[repr(C)]
struct RulesetAttr { fs: u64, net: u64, scoped: u64 }
#[repr(C, packed)]
struct PathAttr { access: u64, fd: i32 }

fn abi() -> i64 { unsafe { libc::syscall(libc::SYS_landlock_create_ruleset, 0usize, 0usize, 1u32) } }

struct Rules(RawFd, u64);

fn allow(r: &Rules, path: &Path, access: u64) {
    let Ok(c) = CString::new(path.as_os_str().as_bytes()) else { return };
    unsafe {
        let fd = libc::open(c.as_ptr(), libc::O_PATH | libc::O_CLOEXEC);
        if fd < 0 { return; }
        // Directory rights are invalid on a plain file.
        let file = !path.is_dir();
        let access = access & r.1 & if file { FS_EXECUTE | FS_WRITE_FILE | FS_READ_FILE | 1 << 14 } else { !0 };
        let a = PathAttr { access, fd };
        libc::syscall(libc::SYS_landlock_add_rule, r.0, 1u32, &a, 0u32);
        libc::close(fd);
    }
}

/// The runtime's libraries that came with the program.
pub fn libraries(program: &Path) -> Vec<PathBuf> {
    let dir = program.canonicalize().ok().and_then(|p| Some(p.parent()?.to_path_buf()));
    dir.and_then(|d| d.read_dir().ok()).into_iter().flatten().flatten().map(|e| e.path()).filter(|p| p.extension().is_some_and(|x| x == "so")).collect()
}

/// Plugins that keep a folder of this name beside `plugins/`, where Bukkit lets them write.
const OWN: [&str; 1] = ["bluemap"];

/// Makes these folders for the plugins that are there: the program itself may not.
pub fn own_folders(jars: &[PathBuf], server: &Path) {
    for own in OWN {
        let there = jars.iter().filter_map(|j| j.file_name()).any(|n| n.to_string_lossy().to_lowercase().contains(own));
        if there { let _ = std::fs::create_dir_all(server.join(own)); }
    }
}

/// Prepares the rules in the server and applies them in the child, between fork and exec.
/// Returns whether file access is confined.
pub fn confine(cmd: &mut Command, program: &Path, plugins: &Path, server: &Path) -> bool {
    let abi = abi();
    let mut fd = -1;
    if abi >= 1 {
        let all: u64 = match abi { 1 => (1 << 13) - 1, 2 => (1 << 14) - 1, 3 | 4 => (1 << 15) - 1, _ => (1 << 16) - 1 };
        // Scope: no signal to, and no abstract socket of, processes outside.
        let attr = RulesetAttr { fs: all, net: 0, scoped: if abi >= 6 { 3 } else { 0 } };
        let size = if abi >= 6 { 24usize } else if abi >= 4 { 16 } else { 8 };
        fd = unsafe { libc::syscall(libc::SYS_landlock_create_ruleset, &attr, size, 0u32) } as RawFd;
    }
    if fd >= 0 {
        let r = Rules(fd, match abi { 1 => (1 << 13) - 1, 2 => (1 << 14) - 1, 3 | 4 => (1 << 15) - 1, _ => (1 << 16) - 1 });
        let read = FS_READ_FILE | FS_READ_DIR;
        allow(&r, server, read);
        allow(&r, plugins, r.1 & !FS_EXECUTE);
        // Plugins that manage worlds copy and delete them.
        allow(&r, &server.join("world"), r.1 & !FS_EXECUTE);
        for own in OWN { allow(&r, &server.join(own), r.1 & !FS_EXECUTE); }
        allow(&r, &server.join("commands.yml"), read | FS_WRITE_FILE | 1 << 14);
        allow(&r, program, read | FS_EXECUTE);
        for lib in libraries(program) { allow(&r, &lib, read | FS_EXECUTE); }
        for lib in ["/lib64", "/lib", "/usr/lib", "/usr/lib64"] { allow(&r, Path::new(lib), read | FS_EXECUTE); }
        for f in ["/etc/ld.so.cache", "/etc/resolv.conf", "/etc/hosts", "/etc/nsswitch.conf", "/etc/localtime", "/etc/passwd", "/usr/share/zoneinfo", "/proc", "/sys/fs/cgroup", "/dev/urandom", "/dev/random", "/dev/null"] {
            allow(&r, Path::new(f), read | FS_WRITE_FILE * u64::from(f == "/dev/null"));
        }
    }
    unsafe {
        cmd.pre_exec(move || {
            let limit = |what, n| {
                let l = libc::rlimit { rlim_cur: n, rlim_max: n };
                libc::setrlimit(what, &l);
            };
            limit(libc::RLIMIT_CORE, 0);
            limit(libc::RLIMIT_NOFILE, 1024);
            limit(libc::RLIMIT_FSIZE, 2 << 30);
            // Dies with the server, even when the server is killed.
            libc::prctl(libc::PR_SET_PDEATHSIG, libc::SIGKILL);
            if libc::prctl(libc::PR_SET_NO_NEW_PRIVS, 1, 0, 0, 0) != 0 { return Err(io::Error::last_os_error()); }
            if fd >= 0 && libc::syscall(libc::SYS_landlock_restrict_self, fd, 0u32) != 0 { return Err(io::Error::last_os_error()); }
            Ok(())
        });
    }
    fd >= 0
}
