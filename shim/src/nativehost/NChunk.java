package nativehost;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.mockbukkit.mockbukkit.world.ChunkMock;

/** A chunk position of a server world. */
final class NChunk extends ChunkMock {
    private final NWorld world;
    private final int x, z;

    NChunk(NWorld w, int x, int z) {
        super(w, x, z);
        world = w;
        this.x = x;
        this.z = z;
    }

    @Override public int getX() { return x; }
    @Override public int getZ() { return z; }
    @Override public NWorld getWorld() { return world; }
    @Override public Block getBlock(int bx, int y, int bz) { return world.getBlockAt((x << 4) + bx, y, (z << 4) + bz); }
    @Override public boolean isLoaded() { return world.isChunkLoaded(x, z); }
    @Override public boolean load() { return load(true); }
    @Override public boolean load(boolean generate) { return world.loadChunk(x, z, generate); }
    @Override public boolean equals(Object o) { return o instanceof NChunk c && c.world == world && c.x == x && c.z == z; }
    @Override public int hashCode() { return Objects.hash(world.getName(), x, z); }
}
