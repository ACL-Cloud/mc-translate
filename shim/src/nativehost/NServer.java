package nativehost;

import static nativehost.Convert.*;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;

/** The server as plugins see it. */
public class NServer extends ServerMock {
    private final Logger log = Logger.getLogger("Minecraft");
    private Console console;
    private final String version, mc;
    private final int max, port, view, sim;
    private final boolean online;
    private final File container = new File(".");

    /** Maps of plugins, by number. */
    Map<Integer, org.mockbukkit.mockbukkit.map.MapViewMock> maps() { return mapViews; }
    void loadMaps() { nextMapId = Maps.load(mapViews); }

    /** brand version, game version, max players, port, view distance, simulation distance, online mode. */
    protected NServer(List<Object> d) {
        version = (String) d.get(0);
        mc = (String) d.get(1);
        max = i(d.get(2));
        port = i(d.get(3));
        view = i(d.get(4));
        sim = i(d.get(5));
        online = b(d.get(6));
        getPlayerList().setMaxPlayers(Integer.MAX_VALUE);
    }

    // Worlds
    @Override public org.bukkit.generator.ChunkGenerator.ChunkData createChunkData(World w) { return new GeneratedChunk(w); }

    void configuredGenerators(File file) {
        if (!file.isFile()) return;
        var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        for (World w : getWorlds()) {
            String name = config.getString("worlds."+w.getName()+".generator");
            if (name == null || w.getGenerator()!=null) continue;
            try {
                var g = org.bukkit.WorldCreator.getGeneratorForName(w.getName(),name,getConsoleSender());
                Generation.attach((NWorld)w,g,null,false);
            } catch (Throwable t) { log.log(java.util.logging.Level.SEVERE,"Generator for "+w.getName(),t); }
        }
    }
    @Override public World createWorld(org.bukkit.WorldCreator c) {
        World had = getWorld(c.name());
        if (had != null) {
            Generation.attach((NWorld)had,c.generator(),c.biomeProvider(),false);
            return had;
        }
        boolean flat = c.type() == org.bukkit.WorldType.FLAT;
        byte[] settings = c.generator() != null || flat ? FlatWorld.settings(c, c.generator() != null) : null;
        Integer generator = c.generator() == null ? null : Generation.reserve();
        var row = Convert.list(Host.call("s.world", c.name(), c.environment().name(), c.seed(), settings, generator));
        NWorld w = new org.bukkit.craftbukkit.CraftWorld(row);
        w.type = c.type();
        w.structures = c.generateStructures();
        addWorld(w);
        // The game puts people on the ground of a flat world, wherever it is.
        if (flat && c.generator() == null && b(row.get(6))) w.setSpawnLocation(0, w.getHighestBlockYAt(0, 0) + 1, 0);
        Generation.attach(w,c.generator(),c.biomeProvider(),b(row.get(6)),generator,b(row.get(7)));
        Events.fire(new org.bukkit.event.world.WorldInitEvent(w));
        Events.fire(new org.bukkit.event.world.WorldLoadEvent(w));
        return w;
    }
    @Override public boolean unloadWorld(World w, boolean save) {
        if (w == null || w == getWorlds().getFirst() || !w.getPlayers().isEmpty()) return false;
        if (!new org.bukkit.event.world.WorldUnloadEvent(w).callEvent()) return false;
        Host.call("s.unload", w.getName(), save);
        Generation.detach((NWorld)w);
        return removeWorld((org.mockbukkit.mockbukkit.world.WorldMock) w);
    }

    static final class Console extends ConsoleCommandSenderMock {
        @Override public void sendMessage(Component m) { Host.cast("log", 1, "", json(m)); }
        @Override public void sendRawMessage(String m) { sendMessage(OldText.read(m)); }
        @Override public void sendRawMessage(UUID s, String m) { sendRawMessage(m); }
        @Override public void sendMessage(String m) { sendRawMessage(m); }
        @Override public String getName() { return "CONSOLE"; }
    }

    @Override public ConsoleCommandSenderMock getConsoleSender() { if (console == null) console = new Console(); return console; }
    @Override public Logger getLogger() { return log; }
    @Override public String getName() { return "Paper"; }
    @Override public String getVersion() { return version + " (MC: " + mc + ")"; }
    @Override public String getMinecraftVersion() { return mc; }
    @Override public String getBukkitVersion() { return mc + ".build.91-beta"; }
    @Override public int getMaxPlayers() { return max; }
    @Override public int getPort() { return port; }
    @Override public int getViewDistance() { return view; }
    @Override public int getSimulationDistance() { return sim; }
    @Override public boolean getOnlineMode() { return online; }
    @Override public File getPluginsFolder() { return Main.pluginsDir; }
    @Override public void reloadData() {
        super.reloadData();
        Main.collectCommands(io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent.Cause.RELOAD);
        Main.commandsChanged();
    }
    @Override public File getWorldContainer() { return container; }
    @Override public java.nio.file.Path getLevelDirectory() { return container.toPath().resolve(getWorlds().isEmpty() ? "world" : getWorlds().getFirst().getName()); }
    @Override public double[] getTPS() { double t = d(Host.call("s.tps")); return new double[]{t, t, t}; }
    @Override public double getAverageTickTime() { return d(Host.call("s.mspt")); }
    @Override public String getMotd() { return (String) Host.call("s.motd"); }
    @Override public boolean hasWhitelist() { return b(Host.call("s.whitelist")); }

    /** Runs commands for a plugin that wants to read what they answer. */
    private static final class Listener extends org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock {
        final java.util.function.Consumer<? super Component> said;
        Listener(java.util.function.Consumer<? super Component> said) { this.said = said; }
        @Override public String getName() { return "FeedbackForwardingSender"; }
        @Override public Component name() { return Component.text(getName()); }
        @Override public void sendMessage(Component m) { said.accept(m); }
        @Override public void sendRawMessage(String m) { said.accept(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(m)); }
        @Override public void sendMessage(String m) { sendRawMessage(m); }
    }
    @Override public CommandSender createCommandSender(java.util.function.Consumer<? super Component> said) { return new Listener(said); }

    @Override
    public boolean dispatchCommand(CommandSender s, String line) {
        String name = line.split(" ", 2)[0];
        if (getCommandMap().getCommand(name) != null) return run(s, line);
        // Free on this server, for operators on Bukkit; as there, a refusal says nothing.
        if (s instanceof Player p && (name.equals("list") || name.equals("random")) && !p.hasPermission("minecraft.command." + name)) return false;
        if (s instanceof Listener l) {
            for (Object x : Convert.list(Host.call("s.exec", l.getName(), line, true))) l.said.accept(Convert.text(x));
            return true;
        }
        String who = s instanceof Player p ? p.getUniqueId().toString() : null;
        return b(Host.call("s.exec", who, line));
    }

    /** Runs a plugin command; the server has already raised the preprocess event. */
    boolean run(CommandSender s, String line) {
        String[] a = line.split(" ");
        if (a.length == 2 && a[0].equals("help")) return Builtin.help(s, a[1]);
        Command c = getCommandMap().getCommand(a[0]);
        if (c == null || !c.testPermissionSilent(s) && s instanceof Player) return false;
        try {
            c.execute(s, a[0], java.util.Arrays.copyOfRange(a, 1, a.length));
        } catch (Throwable t) {
            // Same texts as the reference server.
            Component m = Component.translatable("command.failed", net.kyori.adventure.text.format.NamedTextColor.RED);
            s.sendMessage(s instanceof Player ? m : Component.text("An unexpected error occurred while trying to execute that command", net.kyori.adventure.text.format.NamedTextColor.RED));
            log.log(java.util.logging.Level.SEVERE, "Command exception: /" + line, t);
        }
        return true;
    }

    @Override public int broadcast(Component m) { return broadcast(m, "bukkit.broadcast.user"); }
    @Override public int broadcast(Component m, String perm) {
        int n = 0;
        for (Player p : getOnlinePlayers()) if (p.hasPermission(perm)) { p.sendMessage(m); n++; }
        getConsoleSender().sendMessage(m);
        return n + 1;
    }
    @Override public int broadcastMessage(String m) { return broadcast(OldText.read(m)); }
    @Override public void sendMessage(Component m) { for (Player p : getOnlinePlayers()) p.sendMessage(m); getConsoleSender().sendMessage(m); }

    @Override public OfflinePlayer getOfflinePlayer(String n) { Player p = getPlayerExact(n); return p != null ? p : NOffline.named(n, online); }
    @Override public OfflinePlayer getOfflinePlayer(UUID id) { Player p = getPlayer(id); return p != null ? p : NOffline.of(id); }
    @Override public OfflinePlayer getOfflinePlayerIfCached(String n) { Player p = getPlayerExact(n); return p != null ? p : NOffline.cached(n); }
    @Override public OfflinePlayer[] getOfflinePlayers() { return NOffline.all().stream().map(o -> o.isOnline() ? o.getPlayer() : o).toArray(OfflinePlayer[]::new); }
    @Override public UUID getPlayerUniqueId(String n) { return getOfflinePlayer(n).getUniqueId(); }
    volatile boolean worldsOpen;
    @Override public List<World> getWorlds() { return worldsOpen ? super.getWorlds() : new java.util.ArrayList<>(); }
    @Override public World getWorld(String name) { for (World w : getWorlds()) if (w.getName().equalsIgnoreCase(name)) return w; return null; }
    @Override public World getWorld(UUID id) { for (World w : getWorlds()) if (w.getUID().equals(id)) return w; return null; }
    @Override public org.bukkit.entity.Entity getEntity(UUID id) { return NEntityLink.entity(Host.call("e.info", id.toString())); }
    NPlayer player(Object id) {
        NPlayer p = (NPlayer) getPlayer(UUID.fromString((String) id));
        if (p == null) for (Object x : list(Host.call("players"))) if (list(x).get(0).equals(id)) return Main.arrive(list(x));
        return p;
    }
}
