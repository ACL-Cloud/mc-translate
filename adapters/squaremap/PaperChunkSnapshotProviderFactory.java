package xyz.jpenilla.squaremap.paper.chunksnapshot;

import java.util.concurrent.CompletableFuture;
import nativehost.Blocks;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import org.bukkit.World;
import xyz.jpenilla.squaremap.common.chunksnapshot.*;

public final class PaperChunkSnapshotProviderFactory implements ChunkSnapshotProviderFactory {
    public ChunkSnapshotProvider createChunkSnapshotProvider(ServerLevel level) {
        World world=level.getWorld();
        var type=new DimensionType(world.getEnvironment()==World.Environment.NETHER);
        int min=world.getMinHeight(), height=world.getMaxHeight()-min;
        return (x,z) -> {
            if (!world.isChunkGenerated(x,z) && !world.isChunkLoaded(x,z)) return CompletableFuture.completedFuture(null);
            var data=world.getChunkAt(x,z,false).getChunkSnapshot(true,true,false,false);
            return CompletableFuture.completedFuture(new Snapshot(data,new ChunkPos(x,z),type,min,height));
        };
    }

    private record Snapshot(org.bukkit.ChunkSnapshot data,ChunkPos pos,DimensionType dimensionType,
                            int getMinY,int getHeight) implements ChunkSnapshot {
        public int getHeight(Heightmap.Types type,int x,int z) { return data.getHighestBlockYAt(x&15,z&15); }
        public boolean sectionEmpty(int index) { return index<0 || index>=getHeight/16 || data.isSectionEmpty(index); }
        public BlockState getBlockState(BlockPos p) {
            int x=p.getX()&15,y=p.getY(),z=p.getZ()&15;
            if (y<getMinY || y>getMaxY()) return EmptySectionHolder.AIR;
            var def=Blocks.of(data.getBlockType(x,y,z).getKey().getKey());
            if (def==null) return EmptySectionHolder.AIR;
            int id=def.count==1 ? def.normal : Blocks.id(data.getBlockData(x,y,z).getAsString());
            return new BlockState(id<0 ? def.normal : id);
        }
        public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        public Holder<Biome> getNoiseBiome(int x,int y,int z) {
            var biome=data.getBiome((x&3)<<2,Math.clamp(y<<2,getMinY,getMaxY()),(z&3)<<2);
            return biome==null ? EmptySectionHolder.defaultBiome : Biome.of(biome);
        }
        public Holder<Biome> uniformBiome(int y) { return null; }
    }
}
