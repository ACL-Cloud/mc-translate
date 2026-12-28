//! Runs Bukkit plugins, translated ahead of time to a native program, on a Pumpkin server.
mod api;
mod events;
mod held;
mod link;
mod ops;
mod blocks;
mod packets;
mod sandbox;
mod translate;

use api::{
    Guest,
    exports::pumpkin::plugin::{gametest_callbacks, metadata},
    pumpkin::plugin::{
        command::{Arg, ArgumentType, Command, CommandError, CommandNode, CommandSender, CommandSuggestion, CommandSuggestions, ConsumedArgs, StringType, SuggestionRequest},
        context::Context,
        event::{Event, EventPriority, EventType},
        gametest,
        inventory::Inventory,
        ipc::{IpcMessage, PluginId},
        logging::{self, Level},
        permission::{Permission, PermissionDefault},
        player::Player,
        server::Server,
        text::TextComponent,
        world::{ChunkBuffer, Entity, GenerationPhase},
    },
};
use link::{Link, V};
use std::{
    collections::{HashMap, HashSet},
    os::unix::net::UnixListener,
    path::{Path, PathBuf},
    process::{Child, Command as Process, Stdio},
    sync::{
        Arc, Mutex, OnceLock,
        atomic::{AtomicBool, AtomicU32, AtomicU64, Ordering},
        mpsc::{Sender, channel},
    },
    time::{Duration, Instant},
};

/// Longest time an event may hold the server.
const LIMIT: Duration = Duration::from_secs(20);
/// First command handler id.
const COMMANDS: u32 = 1000;

#[derive(Default)]
pub struct State {
    context: OnceLock<Context>,
    pub server: OnceLock<Server>,
    pub paper_version: String,
    link: Mutex<Option<Arc<Link>>>,
    child: Mutex<Option<Child>>,
    pub players: Mutex<HashMap<String, Arc<Player>>>,
    /// Worlds by the name plugins know, looked up again at each tick.
    pub worlds: Mutex<HashMap<String, Arc<api::pumpkin::plugin::world::World>>>,
    /// Teleports asked by plugins, by player: cause, then "refused".
    pub causes: Mutex<HashMap<String, String>>,
    /// Last teleport told to plugins, by player: moves sent before it are not theirs to see.
    pub teleports: Mutex<HashMap<String, (Instant, (f64, f64, f64))>>,
    /// Last time a teleport command was typed.
    pub teleport_command: Mutex<Option<Instant>>,
    /// Dead players, and when they came back to life.
    pub dead: Mutex<HashMap<String, Option<Instant>>>,
    pub menus: Mutex<HashMap<String, Arc<Inventory>>>,
    commands: Mutex<Vec<String>>,
    events: Mutex<HashSet<u32>>,
    ready: Mutex<Option<Sender<()>>>,
    enabled: AtomicBool,
    stopping: AtomicBool,
    stalls: AtomicU32,
    ticks: AtomicU32,
    tick_ns: AtomicU64,
    tick_max: AtomicU64,
}

pub fn state() -> &'static State {
    static S: OnceLock<State> = OnceLock::new();
    S.get_or_init(|| State { paper_version: "26.4.1-91-native".into(), ..State::default() })
}

pub fn log(level: i64, m: &str) {
    let level = match level { 3 => Level::Error, 2 => Level::Warn, 0 => Level::Debug, _ => Level::Info };
    for l in m.lines() { logging::log(level, l); }
}
pub fn warn(m: &str) { log(2, m); }

/// "PlayerAttack" to "player_attack".
pub fn snake(s: &str) -> String {
    let mut o = String::new();
    for (i, c) in s.char_indices() {
        if c.is_uppercase() && i > 0 && !o.ends_with([':', '_']) { o.push('_'); }
        o.extend(c.to_lowercase());
    }
    o
}

pub fn link() -> Option<Arc<Link>> { state().link.lock().unwrap().clone().filter(|l| l.alive.load(Ordering::Acquire)) }
pub fn ask(op: &str, args: &[V]) -> Option<V> {
    if !state().enabled.load(Ordering::Acquire) { return None; }
    let r = link()?.call(op, args, LIMIT);
    if r.is_some() { state().stalls.store(0, Ordering::Relaxed); }
    r
}

/// While plugins finish their start, they may hold the server for longer.
pub static LOADING: AtomicBool = AtomicBool::new(false);

/// A plugin held the server for the longest time allowed. After four times in a row it is stopped, the server goes on.
pub fn stalled() {
    if LOADING.load(Ordering::Relaxed) { return; }
    if state().stalls.fetch_add(1, Ordering::Relaxed) + 1 >= 4 && let Some(c) = state().child.lock().unwrap().as_mut() {
        log(3, "Plugins hold the server for too long, stopping them");
        let _ = c.kill();
    }
}

/// The server does not wait for the scheduled tasks of plugins: they run next to its own tick, in order.
pub fn next_tick() {
    static TICKS: OnceLock<std::sync::mpsc::SyncSender<()>> = OnceLock::new();
    let tx = TICKS.get_or_init(|| {
        let (tx, rx) = std::sync::mpsc::sync_channel(20);
        let _ = std::thread::Builder::new().name("plugins-ticks".into()).spawn(move || for () in rx { tick(); });
        tx
    });
    // Full: plugins are a second late, those ticks are lost for them.
    let _ = tx.try_send(());
}

fn tick() {
    let t = Instant::now();
    if link().is_none() { return; }
    state().worlds.lock().unwrap().clear();
    ask("tick", &[]);
    let ns = t.elapsed().as_nanos() as u64;
    let s = state();
    s.tick_ns.fetch_add(ns, Ordering::Relaxed);
    s.tick_max.fetch_max(ns, Ordering::Relaxed);
    let n = s.ticks.fetch_add(1, Ordering::Relaxed);
    if n % 20 == 19 { held::tick() }
    if n % 200 == 199 && std::env::var_os("PLUGIN_BRIDGE_STATS").is_some() {
        log(1, &format!("plugin tick: mean {} us, max {} us", s.tick_ns.swap(0, Ordering::Relaxed) / 200_000, s.tick_max.swap(0, Ordering::Relaxed) / 1000));
        let (n, ns, max) = packets::STATS.take();
        if n > 0 { log(1, &format!("plugin packets: {n}, mean {} us, max {} us", ns / n / 1000, max / 1000)); }
    }
}

pub fn want_events(names: &[V]) {
    let Some(c) = state().context.get() else { return };
    let mut have = state().events.lock().unwrap();
    for (name, id, kind) in events::TABLE {
        if names.iter().any(|n| n.str() == *name) && have.insert(*id) { c.register_event(*id, *kind, EventPriority::Normal, true); }
    }
}

pub fn is_plugin_command(name: &str) -> bool { state().commands.lock().unwrap().iter().any(|c| c == name) || name == "help" }

pub fn command_node(name: &str) -> String { format!("{}:command.{}", env!("CARGO_PKG_NAME"), name.replace(':', ".")) }

/// Each entry: name, description, permission.
pub fn register_commands(list: &[V]) {
    let Some(c) = state().context.get() else { return };
    let mut have = state().commands.lock().unwrap();
    for x in list {
        let name = x.at(0).str().to_string();
        if name.is_empty() || name.contains(char::is_whitespace) || have.contains(&name) { continue; }
        let id = COMMANDS + have.len() as u32;
        have.push(name.clone());
        let node = command_node(&name);
        let declared = c.register_permission(&Permission { node: node.clone(), description: String::new(), default: PermissionDefault::Allow, children: vec![] });
        if let Err(e) = declared { log(3, &format!("Command /{name} cannot be declared: {e}")); }
        let cmd = Command::new(&[name], x.at(1).str());
        cmd.execute_with_handler_id(id);
        let rest = CommandNode::argument("args", &ArgumentType::String(StringType::Greedy));
        rest.suggest_with_handler_id(id);
        rest.execute_with_handler_id(id);
        cmd.then(rest);
        c.register_command(cmd, &node);
    }
    drop(have);
    c.reload_commands_for_everyone();
}
pub fn resend_commands() { if let Some(c) = state().context.get() { c.reload_commands_for_everyone(); } }

/// Plugins are enabled: events go to them from now on. Players already here are read by the program itself.
pub fn ready() {
    state().enabled.store(true, Ordering::Release);
    if let Some(t) = state().ready.lock().unwrap().take() { let _ = t.send(()); }
}

pub fn plugin_status(op: &str, a: &[V]) {
    let name = a.first().map_or("", V::str);
    if op == "failed" { log(3, &format!("[{name}] was not loaded: {}", a.get(1).map_or("", V::str))); }
}

fn plugins_dir() -> PathBuf { std::fs::canonicalize("plugins").unwrap_or_else(|_| "plugins".into()) }

fn load() -> Result<(), String> {
    let dir = plugins_dir();
    let t = Instant::now();
    let r = translate::prepare(&dir)?;
    for (name, why) in &r.refused { log(3, &format!("Could not load plugin '{name}': {why}")); }
    for (name, what) in r.notes.iter().filter(|(_, what)| what != "works") { log(2, &format!("Plugin '{name}': {what}")); }
    let Some(program) = r.program else { return Ok(()) };
    log(1, &format!("{} plugin(s) ready in {:.1} s", r.jars.len(), t.elapsed().as_secs_f32()));
    let (tx, rx) = channel();
    *state().ready.lock().unwrap() = Some(tx);
    let (stx, srx) = channel();
    // The child is tied to the thread that starts it, so that thread stays.
    std::thread::Builder::new().name("plugins-run".into()).spawn(move || {
        let mut stx = Some(stx);
        for attempt in 0..4 {
            match run(&program, &dir, &r.jars) {
                Ok(()) => { if let Some(s) = stx.take() { let _ = s.send(Ok(())); } }
                Err(e) => { if let Some(s) = stx.take() { let _ = s.send(Err(e)); } return; }
            }
            let status = loop {
                std::thread::sleep(Duration::from_millis(100));
                match state().child.lock().unwrap().as_mut().map(Child::try_wait) {
                    Some(Ok(None)) => {}
                    Some(Ok(Some(s))) => break s.to_string(),
                    _ => return,
                }
            };
            if state().stopping.load(Ordering::Acquire) { return; }
            log(3, &format!("The plugin program stopped ({status}){}", if attempt < 3 { ", starting it again" } else { "" }));
            state().enabled.store(false, Ordering::Release);
            // Nobody waits any longer for plugins that did not start.
            drop(state().ready.lock().unwrap().take());
            std::thread::sleep(Duration::from_secs(1 << attempt));
        }
    }).map_err(|e| e.to_string())?;
    srx.recv().map_err(|e| e.to_string())??;
    if rx.recv_timeout(Duration::from_secs(120)).is_err() { return Err("the plugin program did not become ready".into()); }
    Ok(())
}

fn run(program: &Path, dir: &Path, jars: &[PathBuf]) -> Result<(), String> {
    let s = |e: std::io::Error| e.to_string();
    let server = std::env::current_dir().map_err(s)?;
    let socket = dir.join(".translated/link");
    std::fs::create_dir_all(dir.join(".translated")).map_err(s)?;
    let _ = std::fs::remove_file(&socket);
    // Relative for both sides: socket paths are limited to 107 bytes.
    let short = Path::new("plugins/.translated/link");
    let listener = UnixListener::bind(short).map_err(s)?;
    let memory = std::env::var("PLUGIN_BRIDGE_MEMORY_MB").ok().and_then(|m| m.parse::<u32>().ok()).unwrap_or(256);
    // Database drivers unpack their library in the temporary folder.
    let tmp = dir.join(".translated/tmp");
    let _ = std::fs::remove_dir_all(&tmp);
    std::fs::create_dir_all(&tmp).map_err(s)?;
    // Plugins expect the server's list of command aliases to be there, and some add theirs.
    let aliases = server.join("commands.yml");
    if !aliases.exists() { std::fs::write(&aliases, "command-block-overrides: []\nignore-vanilla-permissions: false\naliases:\n  icanhasbukkit:\n  - version $1-\n").map_err(s)?; }
    sandbox::own_folders(jars, &server);
    let mut cmd = Process::new(program);
    if let Some(d) = sandbox::libraries(program).first().and_then(|l| l.parent()) { cmd.arg(format!("-Djava.library.path={}", d.display())); }
    // Options of the virtual machine, for the one who runs the server.
    if let Ok(a) = std::env::var("PLUGIN_BRIDGE_ARGS") { cmd.args(a.split_whitespace()); }
    cmd.arg(format!("-Xmx{memory}m")).arg(format!("-Djava.io.tmpdir={}", tmp.display())).arg(short).arg(dir).args(jars).current_dir(&server).env_clear()
        .env("PATH", "").env("HOME", dir).env("LANG", "C.UTF-8").env("TZ", std::env::var("TZ").unwrap_or_default())
        .stdin(Stdio::null()).stdout(Stdio::inherit()).stderr(Stdio::inherit());
    if std::env::var_os("TZ").is_none() { cmd.env_remove("TZ"); }
    #[cfg(feature = "dev")]
    let dev = std::env::var("PLUGIN_BRIDGE_DEV").is_ok();
    #[cfg(not(feature = "dev"))]
    let dev = false;
    if !dev && !sandbox::confine(&mut cmd, program, dir, &server) {
        if std::env::var_os("PLUGIN_BRIDGE_ALLOW_UNCONFINED").is_none() { return Err("this system cannot confine plugins (Landlock is missing)".into()); }
        warn("Plugins are not confined");
    }
    let mut child = cmd.spawn().map_err(s)?;
    listener.set_nonblocking(true).map_err(s)?;
    let end = Instant::now() + Duration::from_secs(if dev { 90 } else { 20 });
    let stream = loop {
        match listener.accept() {
            Ok((c, _)) => break c,
            Err(_) if Instant::now() < end && child.try_wait().map_err(s)?.is_none() => std::thread::sleep(Duration::from_millis(2)),
            Err(e) => { let _ = child.kill(); return Err(format!("the plugin program did not start: {e}")); }
        }
    };
    let _ = std::fs::remove_file(&socket);
    stream.set_nonblocking(false).map_err(s)?;
    state().stalls.store(0, Ordering::Relaxed);
    *state().child.lock().unwrap() = Some(child);
    *state().link.lock().unwrap() = Some(Link::start(stream, ops::exec, || {}).map_err(s)?);
    Ok(())
}

struct Bridge;
api::export!(Bridge with_types_in api);

impl metadata::Guest for Bridge {
    fn get_metadata() -> metadata::PluginMetadata {
        metadata::PluginMetadata {
            name: env!("CARGO_PKG_NAME").into(), version: env!("CARGO_PKG_VERSION").into(), authors: vec![],
            description: env!("CARGO_PKG_DESCRIPTION").into(), dependencies: vec![], permissions: vec![],
        }
    }
}

impl Guest for Bridge {
    fn init_plugin() {}

    fn on_load(context: Context) -> Result<(), String> {
        let _ = state().server.set(context.get_server());
        for (id, kind) in [(events::JOIN, EventType::PlayerJoin), (events::QUIT, EventType::PlayerLeave), (events::TICK, EventType::ServerTickStart),
            (events::COMMAND, EventType::PlayerCommandPreprocess), (events::CONSOLE, EventType::ServerCommand)] {
            context.register_event(id, kind, EventPriority::Normal, true);
        }
        let _ = state().context.set(context);
        // A plugin problem must not stop the server, and must not be silent.
        if let Err(e) = load() { log(3, &format!("Plugins are not loaded: {e}")); }
        Ok(())
    }

    fn on_unload(_: Context) -> Result<(), String> {
        let s = state();
        s.stopping.store(true, Ordering::Release);
        held::release();
        if let Some(l) = link() { l.call("stop", &[], Duration::from_secs(30)); }
        if let Some(mut c) = s.child.lock().unwrap().take() {
            let end = Instant::now() + Duration::from_secs(3);
            while Instant::now() < end && matches!(c.try_wait(), Ok(None)) { std::thread::sleep(Duration::from_millis(5)); }
            let _ = c.kill();
            let _ = c.wait();
        }
        Ok(())
    }

    fn handle_event(id: u32, _: Server, e: &Event) { let _ = events::handle(id, e); }

    fn handle_command(id: u32, sender: CommandSender, _: Server, args: ConsumedArgs) -> Result<i32, CommandError> {
        let Some(name) = state().commands.lock().unwrap().get((id - COMMANDS) as usize).cloned() else { return Ok(0) };
        let rest = match args.get_value("args") { Arg::Simple(s) | Arg::Msg(s) => s, _ => String::new() };
        let line = if rest.is_empty() { name } else { format!("{name} {rest}") };
        match ask("command", &[who(&sender), line.into()]) {
            Some(_) => Ok(1),
            None => Err(CommandError::CommandFailed(TextComponent::text("Plugins did not answer"))),
        }
    }

    fn handle_command_suggestion(_: u32, sender: CommandSender, _: Server, q: SuggestionRequest) -> CommandSuggestions {
        let line = q.input.trim_start_matches('/').to_string();
        // Bukkit completes the last word only.
        let last = q.remaining.rfind(' ').map_or(0, |i| i + 1);
        let values = ask("tab", &[who(&sender), line.into()])
            .map(|v| v.list().iter().map(|s| CommandSuggestion { value: s.str().into(), tooltip: None }).collect())
            .unwrap_or_default();
        CommandSuggestions { start: q.start + last as u32, length: (q.remaining.len() - last) as u32, values }
    }

    fn handle_task(_: u32, _: Server) {}
    fn handle_ipc_message(_: PluginId, _: IpcMessage) -> Result<IpcMessage, String> { Err("not supported".into()) }
    fn handle_ai_goal_can_start(_: u32, _: Server, _: Entity) -> bool { false }
    fn handle_ai_goal_should_continue(_: u32, _: Server, _: Entity) -> bool { false }
    fn handle_ai_goal_start(_: u32, _: Server, _: Entity) {}
    fn handle_ai_goal_tick(_: u32, _: Server, _: Entity) {}
    fn handle_ai_goal_stop(_: u32, _: Server, _: Entity) {}
    fn handle_generate_phase(id: u32, phase: GenerationPhase, chunk: ChunkBuffer) {
        if matches!(phase, GenerationPhase::Biomes) { ops::generation::generate(id, &chunk); }
    }
}

fn who(s: &CommandSender) -> V { s.as_player().map_or(V::Null, |p| ops::uuid(p.get_id()).into()) }

impl gametest_callbacks::Guest for Bridge {
    fn invoke_void(_: gametest::VoidCallbackId) {}
    fn invoke_test(_: gametest::TestCallbackId, _: gametest::Test) {}
    fn invoke_async_test(_: gametest::AsyncTestCallbackId, _: gametest::Test) {}
    fn invoke_block_predicate(_: gametest::BlockPredicateCallbackId, _: gametest::BlockPermutation) -> bool { false }
    fn invoke_entity_predicate(_: gametest::EntityPredicateCallbackId, _: &Entity) -> bool { false }
}
