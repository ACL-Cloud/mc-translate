package nativehost;

import static nativehost.Convert.*;
import org.bukkit.ChunkSnapshot;
import org.bukkit.entity.Entity;
import java.util.*;
import java.util.function.Predicate;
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
    @Override public boolean isGenerated() { return world.isChunkGenerated(x,z); }
    @Override public boolean isForceLoaded() { return world.isChunkForceLoaded(x,z); }
    @Override public void setForceLoaded(boolean v) { world.setChunkForceLoaded(x,z,v); }
    @Override public boolean isEntitiesLoaded() { return isLoaded(); }
    @Override public Entity[] getEntities() { return NEntityLink.entities(Host.call("w.chunkentities",world.getName(),x,z)).toArray(Entity[]::new); }
    @Override public long getInhabitedTime() { return ((Number)Host.call("w.inhabited",world.getName(),x,z)).longValue(); }
    @Override public void setInhabitedTime(long t) { Host.call("w.setinhabited",world.getName(),x,z,t); }
    @Override public BlockState[] getTileEntities() { return getTileEntities(true); }
    @Override public BlockState[] getTileEntities(boolean snapshot) { return getTileEntities(null,snapshot).toArray(BlockState[]::new); }
    @Override public Collection<BlockState> getTileEntities(Predicate<? super Block> filter,boolean snapshot) {
        List<BlockState> states=new ArrayList<>();
        for(Object v:list(Host.call("w.tiles",world.getName(),x,z))) {
            var p=list(v);
            Block block=getBlock(i(p.get(0)),i(p.get(1)),i(p.get(2)));
            if(filter==null || filter.test(block)) states.add(block.getState(snapshot));
        }
        return states;
    }
    @Override public ChunkSnapshot getChunkSnapshot() { return getChunkSnapshot(true,false,false); }
    @Override public ChunkSnapshot getChunkSnapshot(boolean heights,boolean biomes,boolean temp) { return getChunkSnapshot(heights,biomes,temp,true); }
    @Override public ChunkSnapshot getChunkSnapshot(boolean heights,boolean biomes,boolean temp,boolean light) {
        return new NSnapshot(this,list(Host.call("w.snapshot",world.getName(),x,z,biomes||temp,light)));
    }
}
