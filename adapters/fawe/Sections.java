package nativehost;

import com.fastasyncworldedit.bukkit.adapter.AbstractBukkitGetBlocks;
import com.fastasyncworldedit.core.extent.processor.heightmap.HeightMapType;
import com.fastasyncworldedit.core.nbt.FaweCompoundTag;
import com.fastasyncworldedit.core.queue.IChunkSet;
import com.sk89q.worldedit.entity.Entity;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.world.biome.BiomeType;
import com.sk89q.worldedit.world.block.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;

final class Sections extends AbstractBukkitGetBlocks<World, String> {
    // Different queues may hold independent views of the same chunk.
    static final class Gate { long generation; }
    private static final Gate[] GATES = new Gate[1024];
    static { Arrays.setAll(GATES, i -> new Gate()); }
    static Gate gate(String world, int x, int z) {
        return GATES[Objects.hash(world, x, z) & (GATES.length - 1)];
    }
    private final Gate gate;
    private final Fawe adapter;
    private final String world;
    private final int bx, bz;
    private long generation;
    private Map<BlockVector3,FaweCompoundTag> history;
    private ChunkSnapshot snapshot;

    Sections(Fawe adapter, World level, int x, int z) {
        super(level, x, z, level.getMinHeight(), level.getMaxHeight() - 1);
        this.adapter = adapter;
        world = level.getName();
        bx = x << 4;
        bz = z << 4;
        gate = gate(world, x, z);
        Arrays.fill(sectionLocks, gate);
    }
    private void refresh() {
        if (history == null && generation != gate.generation) {
            Arrays.fill(blocks, null);
            snapshot = null;
            generation = gate.generation;
        }
    }
    @Override public char[] update(int index, char[] previous, boolean aggressive) {
        char[] result = new char[4096];
        if (history != null) {
            Arrays.fill(result, BlockTypes.AIR.getDefaultState().getOrdinalChar());
            return result;
        }
        var bytes = (byte[]) Host.call("w.ids", world, bx, (minSectionPosition + index) << 4, bz, 16, 16, 16);
        if (bytes.length != 8192) throw new IllegalStateException("Invalid section length " + bytes.length);
        var ids = ByteBuffer.wrap(bytes);
        for (int i = 0; i < result.length; i++) result[i] = adapter.state(ids.getShort() & 65535).getOrdinalChar();
        return result;
    }
    @Override public char[] load(int layer) {
        synchronized (gate) { refresh(); return super.load(layer); }
    }
    @Override public char[] loadIfPresent(int layer) {
        synchronized (gate) { refresh(); return super.loadIfPresent(layer); }
    }
    @Override public char get(int x, int y, int z) {
        if (y < minHeight || y > maxHeight) return defaultOrdinal();
        return load(y >> 4)[(y & 15) << 8 | (z & 15) << 4 | (x & 15)];
    }
    @Override public boolean hasSection(int layer) {
        return layer >= minSectionPosition && layer <= maxSectionPosition && (history == null || loadIfPresent(layer) != null);
    }
    @Override public boolean hasNonEmptySection(int layer) {
        if (hasSection(layer)) for (char c : load(layer)) if (!BlockState.getFromOrdinal(c).getMaterial().isAir()) return true;
        return false;
    }
    @Override public boolean trim(boolean aggressive) {
        synchronized (gate) {
            if (history != null) return false;
            snapshot = null;
            return super.trim(aggressive);
        }
    }
    @Override public boolean trim(boolean aggressive, int layer) { return history == null && super.trim(aggressive, layer); }
    @Override public FaweCompoundTag tile(int x, int y, int z) {
        synchronized (gate) {
            if (history != null) return history.get(BlockVector3.at(x & 15, y, z & 15));
            var tag = Access.read(world, bx + (x & 15), y, bz + (z & 15));
            return tag == null ? null : FaweCompoundTag.of(tag);
        }
    }
    @Override public Map<BlockVector3,FaweCompoundTag> tiles() {
        synchronized (gate) {
            if (history != null) return history;
            var result = new HashMap<BlockVector3,FaweCompoundTag>();
            for (var entry : Convert.list(Host.call("w.tiles", world, chunkX, chunkZ))) {
                var p = Convert.list(entry);
                int x = Convert.i(p.get(0)), y = Convert.i(p.get(1)), z = Convert.i(p.get(2));
                var tile = tile(x, y, z);
                if (tile != null) result.put(BlockVector3.at(bx + x, y, bz + z), tile);
            }
            return result;
        }
    }
    private ChunkSnapshot snapshot() {
        synchronized (gate) {
            refresh();
            if (snapshot == null) snapshot = serverLevel.getChunkAt(chunkX, chunkZ).getChunkSnapshot(false, true, true, true);
            return snapshot;
        }
    }
    @Override public BiomeType getBiomeType(int x, int y, int z) { return adapter.adapt(snapshot().getBiome(x & 15, y, z & 15)); }
    @Override public int getSkyLight(int x, int y, int z) { return snapshot().getBlockSkyLight(x & 15, y, z & 15); }
    @Override public int getEmittedLight(int x, int y, int z) { return snapshot().getBlockEmittedLight(x & 15, y, z & 15); }
    @Override public int[] getHeightMap(HeightMapType type) {
        int[] heights = new int[256];
        for (int i = 0; i < heights.length; i++) {
            for (int y = maxHeight; y >= minHeight; y--) if (type.includes(getBlock(i & 15, y, i >> 4))) {
                heights[i] = y - minHeight + 1;
                break;
            }
        }
        return heights;
    }
    @Override public Set<Entity> getFullEntities() {
        var entities = new HashSet<Entity>();
        for (var e : serverLevel.getChunkAt(chunkX, chunkZ).getEntities()) entities.add(adapter.adapt(e));
        return entities;
    }
    @Override public Collection<FaweCompoundTag> entities() { return List.of(); }
    @Override public FaweCompoundTag entity(UUID uuid) { return null; }
    @Override public void setLightingToGet(char[][] light, int min, int max) {}
    @Override public void setSkyLightingToGet(char[][] light, int min, int max) {}
    @Override public void setHeightmapToGet(HeightMapType type, int[] data) {}
    @Override public void removeSectionLighting(int layer, boolean sky) {}
    @Override protected void send() {}
    @Override protected CompletableFuture<String> ensureLoaded(World level) { return CompletableFuture.completedFuture(world); }

    private Sections before(IChunkSet set) {
        var copy = new Sections(adapter, serverLevel, chunkX, chunkZ);
        copy.history = new HashMap<>();
        if (set.hasBiomes()) copy.snapshot = snapshot();
        for (int layer = minSectionPosition; layer <= maxSectionPosition; layer++) {
            char[] changes = set.loadIfPresent(layer);
            if (changes == null) continue;
            char[] old = load(layer);
            copy.blocks[layer - minSectionPosition] = old.clone();
            for (int i = 0; i < changes.length; i++) {
                if (changes[i] != 0 && BlockState.getFromOrdinal(old[i]).getMaterial().isTile())
                    copy.remember(i & 15, (layer << 4) + (i >> 8), (i >> 4) & 15);
            }
        }
        for (var p : set.tiles().keySet()) if (!copy.history.containsKey(p)) copy.remember(p.x(), p.y(), p.z());
        return copy;
    }
    private void remember(int x, int y, int z) {
        var nbt = Access.read(world, bx + x, y, bz + z);
        if (nbt != null) history.put(BlockVector3.at(x, y, z), FaweCompoundTag.of(nbt));
    }
    private void write(int layer, char[] changes, boolean physics) {
        var out = ByteBuffer.allocate(4096 * 14);
        for (int i = 0; i < changes.length; i++) {
            if (changes[i] == 0) continue;
            int id = adapter.id(BlockState.getFromOrdinal(changes[i]));
            out.putInt(bx + (i & 15)).putInt((layer << 4) + (i >> 8)).putInt(bz + ((i >> 4) & 15)).putShort((short) id);
        }
        if (out.position() > 0) Host.call("w.put", world, Arrays.copyOf(out.array(), out.position()), physics);
    }
    private void biomes(int layer, BiomeType[] cells) {
        for (int i = 0; i < cells.length; i++) if (cells[i] != null) {
            serverLevel.setBiome(bx + ((i & 3) << 2), (layer << 4) + ((i >> 4) << 2), bz + (i & 12), adapter.adapt(cells[i]));
        }
    }
    @Override protected <T extends Future<T>> T internalCall(IChunkSet set, Runnable finalizer, int key, String name, World level) {
        try {
            synchronized (gate) {
                refresh();
                if (createCopy) copies.put(key, before(set));
                var biomes = set.getBiomes();
                boolean physics = set.getSideEffectSet() != null && set.getSideEffectSet().shouldApply(SideEffect.NEIGHBORS);
                try {
                    for (int layer = Math.max(minSectionPosition, set.getMinSectionPosition()); layer <= Math.min(maxSectionPosition, set.getMaxSectionPosition()); layer++) {
                        char[] changes = set.loadIfPresent(layer);
                        if (changes != null) write(layer, changes, physics);
                        int i = layer - set.getMinSectionPosition();
                        if (biomes != null && biomes[i] != null) biomes(layer, biomes[i]);
                    }
                    set.tiles().forEach((p, tag) -> Access.write(world, bx + p.x(), p.y(), bz + p.z(), tag.linTag()));
                } finally {
                    gate.generation++;
                    Blocks.forget();
                }
            }
        } finally {
            if (finalizer != null) finalizer.run();
        }
        return null;
    }
}
