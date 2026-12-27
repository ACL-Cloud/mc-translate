package org.dynmap.bukkit.helper.v121_4;

import java.util.*;
import java.util.function.Supplier;
import nativehost.Blocks;
import nativehost.NSnapshot;
import org.bukkit.*;
import org.dynmap.DynmapChunk;
import org.dynmap.bukkit.helper.*;
import org.dynmap.common.BiomeMap;
import org.dynmap.common.chunk.*;
import org.dynmap.renderer.DynmapBlockState;

public final class MapChunkCache121_4 extends GenericMapChunkCache {
    private World world;
    public MapChunkCache121_4(GenericChunkCache cache) { super(cache); }
    public void setChunks(BukkitWorld dw,List<DynmapChunk> chunks) {
        world = dw.getWorld();
        super.setChunks(dw,chunks);
    }
    protected GenericChunk getLoadedChunk(DynmapChunk c) { return world.isChunkLoaded(c.x,c.z) ? read(c) : null; }
    protected GenericChunk loadChunk(DynmapChunk c) { return world.isChunkGenerated(c.x,c.z) ? read(c) : null; }
    protected Supplier<GenericChunk> getLoadedChunkAsync(DynmapChunk c) { return () -> getLoadedChunk(c); }
    protected Supplier<GenericChunk> loadChunkAsync(DynmapChunk c) { return () -> loadChunk(c); }

    private static DynmapBlockState state(org.bukkit.block.data.BlockData block) {
        var def = Blocks.of(block.getMaterial().getKey().getKey());
        if (def==null) return DynmapBlockState.AIR;
        int id = def.count>1 ? Blocks.id(block.getAsString()) : def.normal;
        return BukkitVersionHelper.stateByID[id<0 ? def.normal : id];
    }
    private GenericChunk read(DynmapChunk pos) {
        Chunk chunk = world.getChunkAt(pos.x,pos.z,false);
        var data = (NSnapshot)chunk.getChunkSnapshot(true,true,false,true);
        int min = world.getMinHeight(), max = world.getMaxHeight();
        var result = new GenericChunk.Builder(min,max).coords(pos.x,pos.z).chunkStatus("full").inhabitedTicks(chunk.getInhabitedTime());
        var palette = Arrays.stream(data.palette()).map(MapChunkCache121_4::state).toArray(DynmapBlockState[]::new);
        for (int base=min;base<max;base+=16) {
            var section = new GenericChunkSection.Builder();
            byte[] sky = new byte[2048], light = new byte[2048];
            boolean empty = data.isSectionEmpty((base-min)>>4);
            if (empty) section.singleBlockState(DynmapBlockState.AIR);
            for (int i=0;i<4096;i++) {
                int x=i&15, z=(i>>4)&15, y=i>>8, h=base+y, shift=(i&1)*4;
                sky[i>>1] |= data.getBlockSkyLight(x,h,z)<<shift;
                light[i>>1] |= data.getBlockEmittedLight(x,h,z)<<shift;
                if (((x|y|z)&3)==0) section.xyzBiome(x>>2,y>>2,z>>2,
                    BiomeMap.byBiomeResourceLocation(data.getBiome(x,h,z).getKey().toString()));
                if (empty) continue;
                section.xyzBlockState(x,y,z,palette[data.index(x,h,z)]);
            }
            result.addSection(base>>4,section.skyLight(sky).emittedLight(light).build());
        }
        return result.build();
    }
}
