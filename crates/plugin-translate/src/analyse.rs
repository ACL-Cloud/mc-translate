//! What a plugin needs, compared with what the server side offers. Only code that can be reached from the plugin main class counts.
use crate::{
    class::{Class, MemberRef, Method, types},
    jar::{Jar, index},
};
use serde::Serialize;
use std::{
    collections::{BTreeMap, BTreeSet, HashSet, VecDeque},
    path::Path,
};

/// Interfaces of the API whose state lives in the server, and the class that links them to it.
const LINKED: &[(&str, &str)] = &[
    ("org/bukkit/entity/Player", "nativehost/NPlayer"),
    ("org/bukkit/entity/HumanEntity", "nativehost/NPlayer"),
    ("org/bukkit/entity/LivingEntity", "nativehost/NPlayer"),
    ("org/bukkit/entity/Damageable", "nativehost/NPlayer"),
    ("org/bukkit/entity/Entity", "nativehost/NPlayer"),
    ("org/bukkit/command/CommandSender", "nativehost/NPlayer"),
    ("org/bukkit/command/ConsoleCommandSender", "nativehost/NServer$Console"),
    ("org/bukkit/permissions/Permissible", "nativehost/NPlayer"),
    ("org/bukkit/OfflinePlayer", "nativehost/NOffline"),
    ("org/bukkit/ChunkSnapshot", "nativehost/NChunk"),
    ("org/bukkit/WorldBorder", "nativehost/NBorder"),
    ("org/bukkit/World", "nativehost/NWorld"),
    ("org/bukkit/generator/WorldInfo", "nativehost/NWorld"),
    ("org/bukkit/RegionAccessor", "nativehost/NWorld"),
    ("org/bukkit/block/Block", "nativehost/NBlock"),
    ("org/bukkit/Server", "nativehost/NServer"),
    ("org/bukkit/Bukkit", "nativehost/NServer"),
    ("org/bukkit/inventory/PlayerInventory", "nativehost/NInventory"),
];

/// Parts of the API that act on things the link does not carry: they would work in memory only, with no effect in the game.
const NO_EFFECT: &[&str] = &[
    "org/bukkit/scoreboard/", "org/bukkit/boss/", "org/bukkit/Chunk", "org/bukkit/advancement/", "org/bukkit/generator/", "org/bukkit/map/", 
    "org/bukkit/WorldCreator", "org/bukkit/BanList", "org/bukkit/ban/", "org/bukkit/structure/", "org/bukkit/loot/", "org/bukkit/Raid", "org/bukkit/block/BlockState", "org/bukkit/block/Sign",
    "org/bukkit/block/Chest", "org/bukkit/block/Container", "org/bukkit/block/Skull", "org/bukkit/block/CreatureSpawner", "org/bukkit/block/TileState", "org/bukkit/block/ShulkerBox",
    "org/bukkit/help/", "org/bukkit/Particle$", "org/bukkit/inventory/Merchant", "com/destroystokyo/paper/ParticleBuilder",
    "org/bukkit/plugin/messaging/", "io/papermc/paper/dialog/",
];

/// Events raised by the API side itself.
const LOCAL_EVENTS: &[&str] = &["org/bukkit/event/server/PluginEnableEvent", "org/bukkit/event/server/PluginDisableEvent", "org/bukkit/event/server/ServiceRegisterEvent", "org/bukkit/event/server/ServiceUnregisterEvent", "org/bukkit/event/inventory/InventoryOpenEvent"];

const EVENTS_SOURCE: &str = include_str!("../../../shim/src/nativehost/Events.java");
const EVENT_GAPS: &str = include_str!("../../../shim/event-gaps.txt");
const HARMLESS: &str = include_str!("../../../shim/memory-ok.txt");

pub struct Platform {
    classes: BTreeMap<String, Class>,
    /// Interface or class to the test-server classes behind it.
    behind: BTreeMap<String, Vec<String>>,
    events: HashSet<String>,
    harmless: HashSet<&'static str>,
}

#[derive(Serialize, Debug, Clone, PartialEq, Eq, PartialOrd, Ord)]
#[serde(rename_all = "snake_case")]
pub enum Verdict { Accepted, Refused }

#[derive(Serialize, Debug)]
pub struct Report {
    pub file: String,
    pub plugin: String,
    pub version: String,
    pub verdict: Verdict,
    /// Why it is refused, one line for the customer.
    pub reason: Option<String>,
    pub classes: usize,
    pub reachable_classes: usize,
    pub api_methods: usize,
    /// API methods that work, among those used.
    pub api_supported: usize,
    pub events: Vec<String>,
    /// API methods the server side cannot serve, with one place they are used from.
    pub missing_api: BTreeMap<String, String>,
    /// API methods that would change nothing in the game.
    pub without_effect: BTreeMap<String, String>,
    /// Events that would never come.
    pub missing_events: BTreeMap<String, String>,
    /// Server internals (NMS, CraftBukkit): cannot exist outside of the original server.
    pub internals: BTreeMap<String, String>,
    pub generates_code: BTreeMap<String, String>,
    pub loads_classes: BTreeMap<String, String>,
    pub native_or_processes: BTreeMap<String, String>,
    pub reflection: usize,
    pub threads: bool,
    pub network: bool,
    pub database: Vec<String>,
    pub depend: Vec<String>,
    pub libraries: Vec<String>,
    /// Reached code by package root, to see which bundled library asks for what.
    #[serde(skip)]
    pub reached: BTreeSet<String>,
}

fn api(c: &str) -> bool { ["org/bukkit/", "io/papermc/paper/", "com/destroystokyo/paper/", "org/spigotmc/", "co/aikar/timings/"].iter().any(|p| c.starts_with(p)) && !internal(c) }
fn internal(c: &str) -> bool { ["net/minecraft/", "org/bukkit/craftbukkit/", "com/mojang/authlib", "com/mojang/datafixers", "com/mojang/serialization", "ca/spottedleaf/"].iter().any(|p| c.starts_with(p)) }

impl Platform {
    pub fn load(shim: &Path, libs: &Path) -> Result<Self, String> {
        let mut classes = BTreeMap::new();
        index(shim, &mut classes)?;
        index(libs, &mut classes)?;
        if !classes.contains_key("nativehost/Main") { return Err("the server side classes are missing".into()); }
        let mut behind: BTreeMap<String, Vec<String>> = BTreeMap::new();
        for c in classes.values().filter(|c| c.name.starts_with("org/mockbukkit/") && c.access & 0x200 == 0) {
            let mut todo = vec![c.name.clone()];
            let mut seen = BTreeSet::new();
            while let Some(n) = todo.pop() {
                if !seen.insert(n.clone()) { continue; }
                if let Some(k) = classes.get(&n) { todo.extend(k.parent.iter().cloned()); todo.extend(k.interfaces.iter().cloned()); }
            }
            for s in seen { if api(&s) { behind.entry(s).or_default().push(c.name.clone()); } }
        }
        let mut events: HashSet<String> = LOCAL_EVENTS.iter().map(|s| (*s).into()).collect();
        let imports: BTreeMap<&str, String> = EVENTS_SOURCE.lines().filter_map(|l| l.strip_prefix("import ")).map(|l| l.trim_end_matches(';')).map(|l| (l.rsplit('.').next().unwrap(), l.replace('.', "/"))).collect();
        for l in EVENTS_SOURCE.lines().filter(|l| l.contains("SUPPORTED.put(")) {
            for w in l.split(['(', ' ', ',', ')']).filter_map(|w| w.strip_suffix(".class")) { if let Some(f) = imports.get(w) { events.insert(f.clone()); } }
        }
        Ok(Self { classes, behind, events, harmless: HARMLESS.lines().map(str::trim).filter(|l| !l.is_empty() && !l.starts_with('#')).collect() })
    }

    pub fn events(&self) -> impl Iterator<Item = &String> { self.events.iter() }
    pub fn has(&self, c: &str) -> bool { self.classes.contains_key(c) }

    fn supers(&self, c: &str) -> Vec<String> {
        let (mut todo, mut out) = (VecDeque::from([c.to_string()]), vec![]);
        while let Some(n) = todo.pop_front() {
            if out.contains(&n) { continue; }
            if let Some(k) = self.classes.get(&n) { todo.extend(k.parent.iter().cloned()); todo.extend(k.interfaces.iter().cloned()); }
            out.push(n);
        }
        out
    }

    fn find(&self, c: &str, name: &str, desc: &str) -> Option<(&Class, &Method)> {
        self.supers(c).into_iter().filter_map(|n| self.classes.get(&n)).filter_map(|k| Some((k, k.methods.iter().find(|m| m.name == name && m.desc == desc)?))).min_by_key(|(k, m)| {
            // A body beats a declaration, a class beats an interface default.
            (m.access & 0x400 != 0, k.access & 0x200 != 0)
        })
    }

    fn unfinished(m: &Method) -> bool { m.news.iter().any(|n| n.ends_with("/UnimplementedOperationException")) }

    /// None when the call works, or the problem.
    fn check(&self, r: &MemberRef, depth: u8) -> Option<Problem> {
        if let Some((_, to)) = LINKED.iter().find(|(i, _)| *i == r.class) {
            let Some((k, m)) = self.find(to, &r.name, &r.desc) else { return if self.find(&r.class, &r.name, &r.desc).is_some() { None } else { Some(Problem::Missing) } };
            if k.name.starts_with("nativehost/") { return None; }
            if Self::unfinished(m) || m.access & 0x400 != 0 { return Some(Problem::Missing); }
            if k.name.starts_with("org/mockbukkit/") {
                let short = format!("{}.{}", to.rsplit('/').next().unwrap(), r.name);
                return if self.harmless.contains(short.as_str()) || self.harmless.contains(format!("{}.*", to.rsplit('/').next().unwrap()).as_str()) { None } else { Some(Problem::NoEffect) };
            }
            // A default or shared method of the API: it is as good as what it calls.
            if depth > 3 { return None; }
            return m.calls.iter().filter(|c| api(&c.class)).find_map(|c| {
                let same = self.supers(to).contains(&c.class);
                self.check(&if same { MemberRef { class: r.class.clone(), ..c.clone() } } else { c.clone() }, depth + 1)
            });
        }
        if r.class.contains("/event/") {
            let gap = |c: &str| EVENT_GAPS.lines().any(|l| l.split_once('.').is_some_and(|(e, m)| m == r.name && c.rsplit('/').next() == Some(e)));
            if gap(&r.class) { return Some(Problem::NoEffect); }
        }
        if NO_EFFECT.iter().any(|p| r.class.starts_with(p)) { return Some(Problem::NoEffect); }
        if r.class.starts_with("org/bukkit/entity/") && r.class != "org/bukkit/entity/EntityType" { return Some(Problem::NoEffect); }
        let own = self.find(&r.class, &r.name, &r.desc)?;
        if own.1.access & 0x400 == 0 && own.0.access & 0x200 == 0 { return if Self::unfinished(own.1) { Some(Problem::Missing) } else { None }; }
        let mocks = self.behind.get(&r.class)?;
        let bodies: Vec<_> = mocks.iter().filter_map(|c| self.find(c, &r.name, &r.desc)).filter(|(_, m)| m.access & 0x400 == 0).collect();
        if bodies.is_empty() || bodies.iter().all(|(_, m)| Self::unfinished(m)) { Some(Problem::Missing) } else { None }
    }
}

enum Problem { Missing, NoEffect }

pub fn analyse(j: &Jar, p: &Platform, others: &[&Jar]) -> Report {
    let mut r = Report {
        file: j.file.clone(), plugin: j.yml.name.clone(), version: j.yml.version.clone(), verdict: Verdict::Accepted, reason: None, classes: j.classes.len(), reachable_classes: 0, api_methods: 0,
        api_supported: 0, events: vec![], missing_api: BTreeMap::new(), without_effect: BTreeMap::new(), missing_events: BTreeMap::new(), internals: BTreeMap::new(), generates_code: BTreeMap::new(),
        loads_classes: BTreeMap::new(), native_or_processes: BTreeMap::new(), reflection: 0, threads: false, network: false, database: vec![], depend: j.yml.depend.clone(), libraries: j.yml.libraries.clone(), reached: BTreeSet::new(),
    };
    let mut seen: HashSet<(String, String, String)> = HashSet::new();
    let mut made: HashSet<String> = HashSet::new();
    let mut todo: VecDeque<(String, usize)> = VecDeque::new();
    let mut apis: BTreeSet<MemberRef> = BTreeSet::new();
    let mut sql = BTreeSet::new();
    let mut events = BTreeSet::new();

    fn visit(j: &Jar, c: &str, name: &str, desc: &str, seen: &mut HashSet<(String, String, String)>, todo: &mut VecDeque<(String, usize)>) {
        // Up the plugin's own hierarchy, like the call would.
        let mut q = VecDeque::from([c.to_string()]);
        let mut n = 0;
        while let Some(c) = q.pop_front() {
            n += 1;
            if n > 64 { return; }
            let Some(k) = j.classes.get(&c) else { continue };
            if let Some(i) = k.methods.iter().position(|m| m.name == name && m.desc == desc) {
                if seen.insert((c.clone(), name.into(), desc.into())) { todo.push_back((c, i)); }
                return;
            }
            q.extend(k.parent.iter().cloned());
            q.extend(k.interfaces.iter().cloned());
        }
    }
    fn make(j: &Jar, c: &str, made: &mut HashSet<String>, seen: &mut HashSet<(String, String, String)>, todo: &mut VecDeque<(String, usize)>) {
        let mut next = Some(c.to_string());
        while let Some(c) = next {
            let Some(k) = j.classes.get(&c) else { return };
            if !made.insert(c.clone()) { return; }
            for (i, m) in k.methods.iter().enumerate() {
                // Anything the server or a library may call back.
                if (m.access & 0x2 == 0 && m.name != "<init>" || m.name == "<clinit>") && seen.insert((c.clone(), m.name.clone(), m.desc.clone())) { todo.push_back((c.clone(), i)); }
            }
            next = k.parent.clone();
        }
    }
    let main = j.yml.main.replace('.', "/");
    make(j, &main, &mut made, &mut seen, &mut todo);
    visit(j, &main, "<init>", "()V", &mut seen, &mut todo);

    while let Some((cn, i)) = todo.pop_front() {
        let k = &j.classes[&cn];
        let m = &k.methods[i];
        r.reached.insert(cn.clone());
        let from = || format!("{}.{}", cn.replace('/', "."), m.name);
        for n in &m.news { make(j, n, &mut made, &mut seen, &mut todo); }
        for s in m.classes.iter().chain(m.news.iter()) { if internal(s) { r.internals.entry(s.replace('/', ".")).or_insert_with(from); } }
        for f in &m.fields {
            if j.classes.contains_key(&f.class) { visit(j, &f.class, "<clinit>", "()V", &mut seen, &mut todo); }
            for t in std::iter::once(f.class.as_str()).chain(types(&f.desc)) { if internal(t) { r.internals.entry(t.replace('/', ".")).or_insert_with(from); } }
        }
        for s in &m.strings {
            let path = s.replace('.', "/");
            if j.classes.contains_key(&path) { make(j, &path, &mut made, &mut seen, &mut todo); visit(j, &path, "<init>", "()V", &mut seen, &mut todo); }
            if internal(&path) && !s.contains(' ') { r.internals.entry(s.clone()).or_insert_with(from); }
            if let Some(d) = s.strip_prefix("jdbc:") { sql.insert(d.split(':').next().unwrap_or("").to_string()); }
        }
        for c in &m.classes { if j.classes.contains_key(c) && m.name != "<clinit>" { make(j, c, &mut made, &mut seen, &mut todo); } }
        if m.annotations.iter().any(|a| a == "org/bukkit/event/EventHandler") {
            if let Some(e) = types(&m.desc).next() {
                events.insert(e.to_string());
                let own = j.classes.contains_key(e) || others.iter().any(|o| o.classes.contains_key(e));
                if !own && !p.events.contains(e) && !p.supers(e).iter().skip(1).any(|s| s != "org/bukkit/event/Event" && s != "org/bukkit/event/player/PlayerEvent" && p.events.contains(s) && s.ends_with("DamageEvent")) {
                    r.missing_events.entry(e.rsplit('/').next().unwrap().to_string()).or_insert_with(from);
                }
            }
        }
        for c in &m.calls {
            if j.classes.contains_key(&c.class) {
                visit(j, &c.class, &c.name, &c.desc, &mut seen, &mut todo);
                visit(j, &c.class, "<clinit>", "()V", &mut seen, &mut todo);
                if c.name != "<init>" { inherited(j, &c.class, &mut |s| if api(s) && p.find(s, &c.name, &c.desc).is_some() { apis.insert(MemberRef { class: s.into(), ..c.clone() }); }); }
                continue;
            }
            for t in std::iter::once(c.class.as_str()).chain(types(&c.desc)) { if internal(t) { r.internals.entry(t.replace('/', ".")).or_insert_with(from); } }
            if api(&c.class) {
                if apis.insert(c.clone()) {
                    let label = || format!("{}.{}", c.class.rsplit('/').next().unwrap(), c.name);
                    match p.check(c, 0) {
                        Some(Problem::Missing) => { r.missing_api.entry(label()).or_insert_with(from); }
                        Some(Problem::NoEffect) => { r.without_effect.entry(label()).or_insert_with(from); }
                        None => {}
                    }
                }
                continue;
            }
            match (c.class.as_str(), c.name.as_str()) {
                (_, "defineClass" | "defineHiddenClass" | "defineAnonymousClass") => { r.generates_code.entry(c.class.replace('/', ".")).or_insert_with(from); }
                ("java/net/URLClassLoader", _) | ("java/lang/ClassLoader", "<init>") => { r.loads_classes.entry("class loader".into()).or_insert_with(from); }
                ("java/lang/Runtime", "exec") | ("java/lang/ProcessBuilder", "start") => { r.native_or_processes.entry("starts a program".into()).or_insert_with(from); }
                ("java/lang/System" | "java/lang/Runtime", "load" | "loadLibrary") => { r.native_or_processes.entry("loads a native library".into()).or_insert_with(from); }
                ("java/lang/Class", "forName" | "getMethod" | "getDeclaredMethod" | "getField" | "getDeclaredField" | "getConstructor" | "getDeclaredConstructor") => r.reflection += 1,
                (t, _) if t.starts_with("net/bytebuddy/") || t.starts_with("javassist/") || t.starts_with("org/objectweb/asm/ClassWriter") => { r.generates_code.entry(t.split('/').take(3).collect::<Vec<_>>().join(".")).or_insert_with(from); }
                (t, _) if t == "java/lang/Thread" || t.starts_with("java/util/concurrent/Executor") => r.threads = true,
                (t, _) if t.starts_with("java/net/") && t != "java/net/URI" || t.starts_with("java/net/http/") || t.starts_with("javax/net/") => r.network = true,
                (t, _) if t.starts_with("java/sql/") || t.starts_with("javax/sql/") => { sql.insert("jdbc".into()); }
                _ => {}
            }
        }
    }
    r.reachable_classes = r.reached.len();
    r.api_methods = apis.len();
    r.api_supported = apis.iter().filter(|a| p.check(a, 0).is_none()).count();
    r.events = events.iter().map(|e| e.rsplit('/').next().unwrap().to_string()).collect();
    r.database = sql.into_iter().collect();
    decide(&mut r, j, others);
    r
}

fn inherited(j: &Jar, c: &str, f: &mut dyn FnMut(&str)) {
    let Some(k) = j.classes.get(c) else { return };
    for s in k.parent.iter().chain(&k.interfaces) { if j.classes.contains_key(s) { inherited(j, s, f) } else { f(s) } }
}

fn some(m: &BTreeMap<String, String>) -> String {
    let l: Vec<_> = m.keys().take(4).cloned().collect();
    if m.len() > 4 { format!("{} and {} more", l.join(", "), m.len() - 4) } else { l.join(", ") }
}

fn decide(r: &mut Report, j: &Jar, others: &[&Jar]) {
    let mut why = vec![];
    if j.yml.paper { why.push("it uses the newer Paper plugin format (paper-plugin.yml)".to_string()); }
    if !r.internals.is_empty() { why.push(format!("it uses internals of the original Java server ({})", some(&r.internals))); }
    if !r.generates_code.is_empty() { why.push(format!("it creates Java code while running ({})", some(&r.generates_code))); }
    if !r.loads_classes.is_empty() { why.push("it loads other Java code while running".into()); }
    if !r.native_or_processes.is_empty() { why.push(format!("it {}", some(&r.native_or_processes))); }
    if !r.libraries.is_empty() { why.push(format!("it downloads libraries ({})", r.libraries.join(", "))); }
    let missing: Vec<_> = r.depend.iter().filter(|d| !others.iter().any(|o| o.yml.name.eq_ignore_ascii_case(d))).cloned().collect();
    if !missing.is_empty() { why.push(format!("it needs {}", missing.join(", "))); }
    if !r.missing_events.is_empty() { why.push(format!("events not supported yet: {}", some(&r.missing_events))); }
    let mut api = r.missing_api.clone();
    api.extend(r.without_effect.clone());
    if !api.is_empty() { why.push(format!("functions not supported yet: {}", some(&api))); }
    if !why.is_empty() { r.verdict = Verdict::Refused; r.reason = Some(why.join("; ")); }
}

impl Report {
    pub fn text(&self) -> String {
        let mut o = format!("{} {} ({})\n  verdict: {}\n", self.plugin, self.version, self.file, if self.verdict == Verdict::Accepted { "can be translated" } else { "refused" });
        if let Some(w) = &self.reason { o += &format!("  reason: {w}\n"); }
        o += &format!("  classes: {} ({} reachable)\n  API methods used: {}, supported: {}\n  events: {}\n", self.classes, self.reachable_classes, self.api_methods, self.api_supported, self.events.join(", "));
        o += &format!("  reflection calls: {}, threads: {}, network: {}, databases: {}\n", self.reflection, self.threads, self.network, self.database.join(", "));
        for (t, m) in [("not supported", &self.missing_api), ("no effect in the game", &self.without_effect), ("events never raised", &self.missing_events), ("server internals", &self.internals),
            ("creates code", &self.generates_code), ("loads classes", &self.loads_classes), ("system", &self.native_or_processes)] {
            if !m.is_empty() { o += &format!("  {t} ({}):\n", m.len()); for (k, v) in m { o += &format!("    {k}  <- {v}\n"); } }
        }
        o
    }
}
