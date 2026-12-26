package nativehost;

import static nativehost.Convert.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.mockbukkit.mockbukkit.block.BlockMock;
import org.mockbukkit.mockbukkit.world.Coordinate;
import org.mockbukkit.mockbukkit.world.ChunkCoordinate;
import org.mockbukkit.mockbukkit.world.ChunkMock;
import org.mockbukkit.mockbukkit.world.WorldBorderMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** A world of the server. */
public class NWorld extends WorldMock {
    private final String name;
    private final UUID uuid;
    private final NamespacedKey key;
    private final long seed;

    /** name, uuid, dimension, min y, max y, seed. */
    protected NWorld(List<Object> d) {
        super(Material.AIR, Biome.PLAINS, i(d.get(3)), i(d.get(4)), 0);
        name = (String) d.get(0);
        uuid = UUID.fromString((String) d.get(1));
        key = NamespacedKey.fromString((String) d.get(2));
        seed = ((Number) d.get(5)).longValue();
        String k = key.getKey();
        setEnvironment(k.contains("nether") ? Environment.NETHER : k.contains("end") ? Environment.THE_END : Environment.NORMAL);
    }

    @Override public String getName() { return name; }
    @Override public UUID getUID() { return uuid; }
    @Override public NamespacedKey getKey() { return key; }
    @Override public net.kyori.adventure.key.Key key() { return key; }
    @Override public long getSeed() { return seed; }
    @Override public BlockMock createBlock(Coordinate c) { return new org.bukkit.craftbukkit.block.CraftBlock(this, c.x, c.y, c.z); }
    @Override public BlockMock getBlockAt(Coordinate c) { return new org.bukkit.craftbukkit.block.CraftBlock(this, c.x, c.y, c.z); }
    @Override public BlockMock getBlockAt(int x, int y, int z) { return new org.bukkit.craftbukkit.block.CraftBlock(this, x, y, z); }
    @Override public Location getSpawnLocation() { return place(Host.call("w.spawn", name)); }
    @Override public boolean setSpawnLocation(Location l) { Host.call("w.setspawn", name, l.getBlockX(), l.getBlockY(), l.getBlockZ(), l.getYaw(), l.getPitch()); return true; }
    @Override public boolean setSpawnLocation(int x, int y, int z) { return setSpawnLocation(new Location(this, x, y, z)); }
    @Override public int getHighestBlockYAt(int x, int z) { return i(Host.call("w.top", name, x, z)); }
    @Override public int getHighestBlockYAt(Location l) { return getHighestBlockYAt(l.getBlockX(), l.getBlockZ()); }
    @Override public Block getHighestBlockAt(int x, int z) { return getBlockAt(x, getHighestBlockYAt(x, z), z); }
    @Override public Block getHighestBlockAt(Location l) { return getHighestBlockAt(l.getBlockX(), l.getBlockZ()); }
    @Override public long getTime() { return ((Number) Host.call("w.time", name)).longValue() % 24000L; }
    @Override public void setTime(long t) { Host.call("w.settime", name, ((t % 24000L) + 24000L) % 24000L); }
    @Override public long getFullTime() { return ((Number) Host.call("w.time", name)).longValue(); }
    @Override public void setFullTime(long t) { Host.call("w.settime", name, t); }
    @Override public boolean isDayTime() { long t = getTime(); return t < 12300 || t > 23850; }
    @Override public boolean hasStorm() { return b(Host.call("w.rain", name)); }
    @Override public void setStorm(boolean s) { Host.call("w.setrain", name, s); }
    @Override public boolean isThundering() { return b(Host.call("w.thunder", name)); }
    @Override public void setThundering(boolean s) { Host.call("w.setthunder", name, s); }
    @Override public boolean isClearWeather() { return !hasStorm() && !isThundering(); }
    @Override public boolean isChunkLoaded(int x, int z) { return b(Host.call("w.loaded", name, x, z)); }
    @Override public ChunkMock getChunkAt(ChunkCoordinate c) { return new NChunk(this, c.getX(), c.getZ()); }
    @Override public ChunkMock getChunkAt(int x, int z, boolean generate) { return new NChunk(this, x, z); }
    @Override public boolean loadChunk(int x, int z, boolean generate) { return b(Host.call("w.load", name, x, z, generate)); }
    @Override public void loadChunk(int x, int z) { loadChunk(x, z, true); }
    @Override public WorldBorderMock getWorldBorder() { if (border == null) border = new NBorder(this); return border; }
    private NBorder border;
    @Override public Difficulty getDifficulty() { return Difficulty.valueOf((String) Host.call("w.difficulty", name)); }
    @Override public void playSound(Location l, Sound s, float v, float p) { playSound(l, s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, String s, float v, float p) { playSound(l, s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, Sound s, SoundCategory c, float v, float p) { playSound(l, org.bukkit.Registry.SOUNDS.getKey(s).getKey(), c, v, p); }
    @Override public void playSound(Location l, String s, SoundCategory c, float v, float p) { Host.cast("w.sound", place(l), s, low(c), v, p); }
    @Override public void sendMessage(Component m) { for (Player p : getPlayers()) p.sendMessage(m); }

    @Override
    public List<Player> getPlayers() {
        List<Player> out = new ArrayList<>();
        for (Player p : Host.server.getOnlinePlayers()) if (p.getWorld() == this) out.add(p);
        return out;
    }

    @Override public int getPlayerCount() { return getPlayers().size(); }
    @Override public Collection<Player> getNearbyPlayers(Location l, double r) {
        List<Player> out = new ArrayList<>();
        for (Player p : getPlayers()) if (p.getLocation().distanceSquared(l) <= r * r) out.add(p);
        return out;
    }
    @Override public int hashCode() { return uuid.hashCode(); }
    @Override public boolean equals(Object o) { return o instanceof NWorld w && w.uuid.equals(uuid); }
}
