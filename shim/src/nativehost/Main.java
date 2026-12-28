package nativehost;

import static nativehost.Convert.*;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommand;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.java.JavaPlugin;
import org.mockbukkit.mockbukkit.MockBukkit;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;

/** Program started by the server: prog SOCKET PLUGINS_DIR JAR... */
public final class Main {
    static final Logger log = Logger.getLogger("");
    static File pluginsDir;
    private static final List<JavaPlugin> PLUGINS = new ArrayList<>();
    private static List<Object> lastWanted = List.of();
    private static Set<String> lastCommands = Set.of();

    private Main() {}

    public static void main(String[] a) throws Exception {
        pluginsDir = new File(a[1]);
        // Guice then calls constructors by reflection instead of making classes while running.
        System.setProperty("guice_bytecode_gen_option", "DISABLED");
        System.setProperty("guice_custom_class_loading", "OFF");
        Rpc rpc = Host.rpc = new Rpc(a[0], Main::handle);
        rpc.start();
        route();
        List<Object> hello = list(Host.call("hello", 1));
        NServer server = Host.server = new org.bukkit.craftbukkit.CraftServer(list(hello.get(0)));
        MockBukkit.mock(server);
        org.mockbukkit.mockbukkit.profile.PlayerProfileMock.accounts = Accounts::complete;
        route();
        for (Object w : list(hello.get(1))) server.addWorld(new org.bukkit.craftbukkit.CraftWorld(list(w)));
        NOffline.open(pluginsDir);
        server.loadMaps();
        PlayerFile.open(server.getWorldContainer());
        Net.open();
        org.bukkit.util.permissions.DefaultPermissions.registerCorePermissions();
        Builtin.register(server);
        for (int n = 2; n < a.length; n++) PluginLoading.UNITS.add(new PluginLoading.Unit(server, new File(a[n]), pluginsDir));
        PluginLoading.ready();
        List<PluginLoading.Unit> order = PluginLoading.order(PluginLoading.UNITS);
        Set<PluginLoading.Unit> failed = new HashSet<>();
        for (PluginLoading.Unit u : order) {
            if (u.paper == null) continue;
            try {
                u.paper.start(u);
            } catch (Throwable t) {
                failed.add(u);
                log.log(Level.SEVERE, "Could not start plugin '" + u.jar.getName() + "'", t);
                Host.cast("failed", u.description.getName(), String.valueOf(t));
            }
        }
        // Every plugin exists before the first is loaded: some reach another one from their constructor.
        java.util.Map<PluginLoading.Unit, JavaPlugin> made = new java.util.LinkedHashMap<>();
        for (PluginLoading.Unit u : order) {
            if (failed.contains(u)) continue;
            try {
                made.put(u, u.create());
            } catch (Throwable t) {
                failed.add(u);
                log.log(Level.SEVERE, "Could not load plugin '" + u.jar.getName() + "'", t);
                Host.cast("failed", u.description.getName(), String.valueOf(t));
            }
        }
        for (var m : made.entrySet()) {
            PluginLoading.Unit u = m.getKey();
            JavaPlugin p = m.getValue();
            try {
                Logger.getLogger(u.description.getName()).info("Loading server plugin " + u.description.getFullName());
                for (Permission perm : u.description.getPermissions()) if (server.getPluginManager().getPermission(perm.getName()) == null) server.getPluginManager().addPermission(perm);
                server.getPluginManagerMock().registerLoadedPlugin(p);
                PLUGINS.add(p);
            } catch (Throwable t) {
                failed.add(u);
                log.log(Level.SEVERE, "Could not load plugin '" + u.jar.getName() + "'", t);
                Host.cast("failed", u.description.getName(), String.valueOf(t));
            }
        }
        for (JavaPlugin p : PLUGINS) if (p.getPluginMeta().getLoadOrder() == org.bukkit.plugin.PluginLoadOrder.STARTUP) enable(server, p);
        // As on the original server, plugins see no world before this point: some take one for a reload.
        server.worldsOpen = true;
        for (var w : server.getWorlds()) Events.fire(new org.bukkit.event.world.WorldInitEvent(w));
        for (var w : server.getWorlds()) Events.fire(new org.bukkit.event.world.WorldLoadEvent(w));
        for (JavaPlugin p : PLUGINS) if (p.getPluginMeta().getLoadOrder() != org.bukkit.plugin.PluginLoadOrder.STARTUP) enable(server, p);
        server.configuredGenerators(new File(server.getWorldContainer(),"bukkit.yml"));
        NScoreboard.start();
        collectCommands(ReloadableRegistrarEvent.Cause.INITIAL);
        for (Object p : list(Host.call("players"))) if (server.getPlayer(UUID.fromString((String) list(p).get(0))) == null) arrive(list(p));
        sync();
        Net.check();
        Host.cast("ready");
        rpc.serve();
    }

    private static void enable(NServer server, JavaPlugin p) {
        long t = System.nanoTime();
        try {
            p.getLogger().info("Enabling " + p.getPluginMeta().getDisplayName());
            server.getPluginManager().enablePlugin(p);
        } catch (Throwable x) {
            log.log(Level.SEVERE, "Error occurred while enabling " + p.getPluginMeta().getDisplayName() + " (Is it up to date?)", x);
            Host.cast("failed", p.getName(), String.valueOf(x));
            try { server.getPluginManager().disablePlugin(p); } catch (Throwable y) { log.log(Level.SEVERE, "disable", y); }
        }
        Host.cast("enabled", p.getName(), p.getPluginMeta().getVersion(), p.isEnabled(), (System.nanoTime() - t) / 1000);
    }

    /** Asks plugins for the commands they give through the registrar, then writes the help of all of them. */
    static void collectCommands(ReloadableRegistrarEvent.Cause cause) {
        var registrar = org.mockbukkit.mockbukkit.command.brigadier.PaperCommandsMock.INSTANCE;
        registrar.reset();
        org.mockbukkit.mockbukkit.plugin.lifecycle.event.LifecycleEventRunnerMock.INSTANCE.callReloadableRegistrarEvent(LifecycleEvents.COMMANDS,
            registrar, io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner.class, cause);
        var help = Host.server.getHelpMap();
        for (Command c : new HashSet<>(Host.server.getCommandMap().getKnownCommands().values()))
            if (help.getHelpTopic("/" + c.getLabel()) == null) help.addTopic(new org.bukkit.help.GenericCommandHelpTopic(c));
    }

    static volatile int ticks;

    private static void tick() {
        NEntityLink.flush();
        ++ticks;
        Host.runLater();
        Generation.tick();
        Host.server.getScheduler().performOneTick();
        // Permissions can change at any time (operators, permission plugins).
        if (ticks % 20 == 0) Net.check();
        Maps.tick(Host.server.maps());
        if (ticks % 20 == 0 && Loader.CAPTURE != null) for (PluginLoading.Unit u : PluginLoading.UNITS) u.keep();
        if (ticks % 20 == 0) for (var p : Host.server.getOnlinePlayers()) allow((NPlayer) p);
    }

    /** Hides the commands a player has no right to, like the reference server. */
    static void allow(NPlayer p) {
        p.isOp();
        // Some plugins look the world up for each of their hundreds of commands.
        p.checking = p.getWorld();
        java.util.Map<String, Boolean> now = new java.util.HashMap<>();
        try {
            for (var e : Host.server.getCommandMap().getKnownCommands().entrySet()) {
                Command c = e.getValue();
                if (c.getPermission() != null && !c.getPermission().isEmpty() && !c.testPermissionSilent(p)) now.put(e.getKey(), false);
            }
        } finally { p.checking = null; }
        java.util.Map<String, Boolean> was = p.allowed == null ? java.util.Map.of() : p.allowed;
        if (now.equals(was) && p.allowed != null) return;
        List<Object> diff = new ArrayList<>();
        for (String k : now.keySet()) if (!was.containsKey(k)) diff.add(List.of(k, false));
        for (String k : was.keySet()) if (!now.containsKey(k)) diff.add(List.of(k, true));
        p.allowed = now;
        Host.cast("p.allow", p.getUniqueId().toString(), diff);
    }

    /** Sends every logger to the server console. */
    private static void route() {
        for (Handler h : log.getHandlers()) log.removeHandler(h);
        log.setLevel(Level.INFO);
        log.addHandler(new Handler() {
            @Override public void publish(LogRecord r) {
                if (r.getLevel().intValue() < Level.INFO.intValue()) return;
                // The API looks for a downloader that is not needed here.
                if (r.getMessage() != null && r.getMessage().startsWith("Could not initialize LibraryLoader")) return;
                String m = new java.util.logging.SimpleFormatter().formatMessage(r);
                if (r.getThrown() != null) {
                    StringWriter w = new StringWriter();
                    r.getThrown().printStackTrace(new PrintWriter(w));
                    m += "\n" + w;
                }
                int lvl = r.getLevel().intValue() >= Level.SEVERE.intValue() ? 3 : r.getLevel().intValue() >= Level.WARNING.intValue() ? 2 : 1;
                Host.cast("log", lvl, r.getLoggerName() == null ? "" : r.getLoggerName(), m);
            }
            @Override public void flush() {}
            @Override public void close() {}
        });
    }

    /** The last player that asked to enter. */
    private static NPlayer candidate;
    static NPlayer candidate(List<Object> d) {
        UUID id = UUID.fromString((String) d.get(0));
        NPlayer p = new org.bukkit.craftbukkit.entity.CraftPlayer(Host.server, id, (String) d.get(1), i(d.get(2)), (String) d.get(3));
        // Forge clients add their mark after a zero character.
        if (d.size() > 4 && d.get(4) instanceof String host) p.asked = java.net.InetSocketAddress.createUnresolved(host.split("\0")[0], Host.server.getPort());
        p.connected = false;
        p.recalculatePermissions();
        p.before = NOffline.of(id).hasPlayedBefore();
        p.first = NOffline.of(id).getFirstPlayed();
        return candidate = p;
    }

    static NPlayer arrive(List<Object> d) {
        NServer s = Host.server;
        UUID id = UUID.fromString((String) d.get(0));
        NPlayer old = (NPlayer) s.getPlayer(id);
        if (old != null) return old;
        // The object plugins got at login stays the same afterwards.
        NPlayer p = candidate != null && candidate.getUniqueId().equals(id) && candidate.getEntityId() == i(d.get(2)) ? candidate : candidate(d);
        candidate = null;
        p.connected = true;
        s.getPlayerList().addPlayer(p);
        s.registerEntity(p);
        p.recalculatePermissions();
        NOffline.met(p, false);
        allow(p);
        return p;
    }

    static void leave(NPlayer p) {
        NOffline.met(p, true);
        p.left();
        Host.server.maps().values().forEach(m -> m.forget(p));
        Host.server.getPlayerList().disconnectPlayer(p);
        Host.server.unregisterEntity(p);
    }


    static Object handle(String op, List<Object> a) throws Throwable {
        if (op.equals("event") || op.equals("command")) Blocks.forget();
        try {
            return switch (op) {
                case "tick" -> { tick(); yield null; }
                case "event" -> Events.handle((String) a.get(0), list(a.get(1)));
                case "command" -> run(a.get(0) == null ? Host.server.getConsoleSender() : Host.server.player(a.get(0)), (String) a.get(1));
                case "tab" -> new ArrayList<Object>(complete(a));
                case "ping" -> true;
                case "stop" -> { stop(); yield null; }
                default -> throw new IllegalArgumentException("unknown request " + op);
            };
        } finally {
            NEntityLink.flush();
            NInventory.flushAll();
            NScoreboard.flush();
            Menus.refresh();
            // Listeners and commands change rarely: looked at once per second, and at once after commands.
            if (!op.equals("tick") && !op.equals("event") || ticks % 20 == 0) sync();
        }
    }

    /** A command its sender has no right to does not exist for him: the message is the one of the game. */
    private static boolean run(org.bukkit.command.CommandSender s, String line) {
        if (s instanceof NPlayer p) p.isOp();
        if (Host.server.run(s, line)) return true;
        var red = net.kyori.adventure.text.format.NamedTextColor.RED;
        if (s != null) s.sendMessage(net.kyori.adventure.text.Component.empty().append(net.kyori.adventure.text.Component.translatable("command.unknown.command", red))
            .appendNewline().append(net.kyori.adventure.text.Component.text(line, red, net.kyori.adventure.text.format.TextDecoration.UNDERLINED))
            .append(net.kyori.adventure.text.Component.translatable("command.context.here", red, net.kyori.adventure.text.format.TextDecoration.ITALIC)));
        return false;
    }

    private static List<String> complete(List<Object> a) {
        String line = (String) a.get(1);
        int sp = line.indexOf(' ');
        if (sp < 0) return List.of();
        Command c = Host.server.getCommandMap().getCommand(line.substring(0, sp));
        if (c == null) return List.of();
        var sender = a.get(0) == null ? Host.server.getConsoleSender() : Host.server.player(a.get(0));
        try {
            List<String> l = c.tabComplete(sender, line.substring(0, sp), line.substring(sp + 1).split(" ", -1));
            return l == null ? List.of() : l;
        } catch (Throwable t) {
            log.log(Level.SEVERE, "Unhandled exception during tab completion for command '/" + line + "'", t);
            return List.of();
        }
    }

    public static void commandsChanged() { if (Host.rpc != null) sync(); }

    /** Tells the server which events and commands plugins now use. */
    private static void sync() {
        List<Object> w = Events.wanted();
        if (!w.equals(lastWanted)) {
            lastWanted = w;
            Host.cast("events", w);
        }
        Set<String> names = Host.server.getCommandMap().getKnownCommands().keySet();
        if (names.size() != lastCommands.size() || !names.equals(lastCommands)) {
            lastCommands = new HashSet<>(names);
            List<Object> out = new ArrayList<>();
            for (var e : Host.server.getCommandMap().getKnownCommands().entrySet()) {
                Command c = e.getValue();
                String owner = c instanceof PluginCommand pc ? pc.getPlugin().getName() : "";
                if (owner.isEmpty() && (c.getClass().getName().startsWith("org.bukkit.command.defaults") || c.getClass().getName().startsWith("org.mockbukkit") && !(c instanceof org.bukkit.command.PluginIdentifiableCommand))) continue;
                out.add(java.util.Arrays.asList(e.getKey(), c.getDescription(), c.getPermission() == null ? "" : c.getPermission()));
            }
            Host.cast("commands", out);
        }
    }

    private static void stop() {
        Maps.save(Host.server.maps());
        for (int n = PLUGINS.size() - 1; n >= 0; n--) {
            JavaPlugin p = PLUGINS.get(n);
            if (!p.isEnabled()) continue;
            try {
                p.getLogger().info("Disabling " + p.getPluginMeta().getDisplayName());
                Host.server.getPluginManager().disablePlugin(p);
            } catch (Throwable t) {
                log.log(Level.SEVERE, "Error occurred while disabling " + p.getName(), t);
            }
        }
        NOffline.close();
        Host.rpc.stopped = true;
    }
}
