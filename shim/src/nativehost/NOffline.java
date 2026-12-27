package nativehost;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.mockbukkit.mockbukkit.entity.OfflinePlayerMock;

/** A player who may not be connected. The server remembers who came, like the user cache of the original one. */
final class NOffline extends OfflinePlayerMock {
    record Seen(String name, UUID id, long first, long last) {}
    private static final Map<UUID, Seen> KNOWN = new LinkedHashMap<>();
    private static Path file;
    private final UUID id;
    private final String name;

    private NOffline(UUID id, String name) {
        super(id, name);
        this.id = id;
        this.name = name;
    }

    static void open(File dir) {
        file = dir.toPath().resolve(".translated/players");
        try {
            for (String l : Files.readAllLines(file)) {
                String[] p = l.split("\t");
                if (p.length == 4) KNOWN.put(UUID.fromString(p[0]), new Seen(p[1], UUID.fromString(p[0]), Long.parseLong(p[2]), Long.parseLong(p[3])));
            }
        } catch (IOException | IllegalArgumentException e) {
            // First start, or a damaged line: names are learnt again.
        }
    }

    static synchronized void met(Player p, boolean leaving) {
        long now = System.currentTimeMillis();
        Seen was = KNOWN.get(p.getUniqueId());
        KNOWN.put(p.getUniqueId(), new Seen(p.getName(), p.getUniqueId(), was == null ? now : was.first, now));
        if (was != null && !leaving && was.name.equals(p.getName())) return;
        StringBuilder b = new StringBuilder();
        for (Seen s : KNOWN.values()) b.append(s.id).append('\t').append(s.name).append('\t').append(s.first).append('\t').append(s.last).append('\n');
        text = b.toString();
        SAVING.execute(NOffline::save);
    }

    /** What the file must contain, null once written. Slow disks do not hold up the server. */
    private static volatile String text;
    private static final java.util.concurrent.ExecutorService SAVING = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "known players"); t.setDaemon(true); return t; });
    private static synchronized String take() { String b = text; text = null; return b; }
    private static void save() {
        String b = take();
        if (b == null) return;
        try {
            Path t = file.resolveSibling("players.new");
            Files.createDirectories(file.getParent());
            Files.writeString(t, b);
            Files.move(t, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Main.log.warning("Cannot save the list of known players: " + e);
        }
    }
    static void close() {
        SAVING.shutdown();
        try { SAVING.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static NOffline of(UUID id) { Seen s = KNOWN.get(id); return new NOffline(id, s == null ? null : s.name); }
    static synchronized NOffline cached(String name) {
        Seen best = null;
        for (Seen s : KNOWN.values()) if (s.name.equalsIgnoreCase(name) && (best == null || s.last > best.last)) best = s;
        return best == null ? null : new NOffline(best.id, best.name);
    }
    static synchronized List<NOffline> all() {
        List<NOffline> l = new ArrayList<>();
        for (Seen s : KNOWN.values()) l.add(new NOffline(s.id, s.name));
        return l;
    }

    /** Like the original server: known players, then the account service in online mode, then the offline identifier. */
    static NOffline named(String name, boolean online) {
        NOffline k = cached(name);
        if (k != null) return k;
        if (online) try {
            Accounts a = Accounts.named(name);
            if (a != null) return new NOffline(a.id(), a.name());
        } catch (IOException e) {
            // No network.
        }
        return new NOffline(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name);
    }

    private Location position(boolean respawn) {
        Player player = getPlayer();
        if (player!=null) return respawn ? player.getRespawnLocation() : player.getLocation();
        try {
            PlayerFile data = PlayerFile.load(id);
            return respawn ? data.respawnLocation() : data.location();
        } catch (IOException e) {
            Main.log.warning("Cannot read player position for " + id + ": " + e);
            return null;
        }
    }
    @Override public Location getLocation() { return position(false); }
    @Override public Location getRespawnLocation() { return position(true); }
    @Override public Location getRespawnLocation(boolean validate) {
        Player player = getPlayer();
        return player==null ? position(true) : player.getRespawnLocation(validate);
    }

    @Override public String getName() { return name; }
    @Override public UUID getUniqueId() { return id; }
    @Override public boolean isOnline() { return getPlayer() != null; }
    @Override public boolean isConnected() { return isOnline(); }
    @Override public Player getPlayer() { return Host.server.getPlayer(id); }
    @Override public boolean hasPlayedBefore() { return KNOWN.containsKey(id); }
    @Override public long getFirstPlayed() { Seen s = KNOWN.get(id); return s == null ? 0 : s.first; }
    @Override public long getLastPlayed() { Seen s = KNOWN.get(id); return s == null ? 0 : s.last; }
    @Override public long getLastLogin() { return getLastPlayed(); }
    @Override public long getLastSeen() { return isOnline() ? System.currentTimeMillis() : getLastPlayed(); }
    @Override public boolean isOp() { return (Boolean) Host.call("s.op", id.toString()); }
    @Override public boolean equals(Object o) { return o instanceof org.bukkit.OfflinePlayer p && p.getUniqueId().equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
}
