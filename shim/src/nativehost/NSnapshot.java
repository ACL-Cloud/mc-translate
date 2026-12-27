package nativehost;

import static nativehost.Convert.*;
import java.util.List;
import java.util.Arrays;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import net.kyori.adventure.key.Key;

public final class NSnapshot implements ChunkSnapshot {
    private final int x,z,min,max;
    private final String name;
    private final Key key;
    private final long time;
    private final int[] cells;
    private final BlockData[] palette;
    private final Biome[] biomes;
    NSnapshot(NChunk chunk,List<Object> data) {
        NWorld w=chunk.getWorld();
        x=chunk.getX(); z=chunk.getZ(); min=w.getMinHeight(); max=w.getMaxHeight();
        name=w.getName(); key=w.key();
        time=((Number)data.get(3)).longValue();
        palette=list(data.get(0)).stream().map(s->Host.server.createBlockData((String)s)).toArray(BlockData[]::new);
        var packed=java.nio.ByteBuffer.wrap((byte[])data.get(1)).order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        cells=new int[packed.remaining()];
        packed.get(cells);
        biomes=list(data.get(2)).stream().map(NWorld::biome).toArray(Biome[]::new);
    }
    public int getX() { return x; }
    public int getZ() { return z; }
    public String getWorldName() { return name; }
    public Key getWorldKey() { return key; }
    public long getCaptureFullTime() { return time; }
    /** The place of a block in {@link #palette()}: for code that reads whole chunks. */
    public int index(int x,int y,int z) { return cell(x,y,z)&65535; }
    public BlockData[] palette() { return palette; }
    private int cell(int x,int y,int z) { return cells[(y-min)*256+16*z+x]; }
    public Material getBlockType(int x,int y,int z) { return palette[cell(x,y,z)&65535].getMaterial(); }
    public BlockData getBlockData(int x,int y,int z) { return palette[cell(x,y,z)&65535].clone(); }
    public int getData(int x,int y,int z) { return 0; }
    public int getBlockSkyLight(int x,int y,int z) { return (cell(x,y,z)>>16)&15; }
    public int getBlockEmittedLight(int x,int y,int z) { return (cell(x,y,z)>>20)&15; }
    public int getHighestBlockYAt(int x,int z) {
        for(int y=max-1;y>=min;y--) if(!getBlockType(x,y,z).isAir()) return y;
        return min-1;
    }
    public Biome getBiome(int x,int z) { return getBiome(x,0,z); }
    public Biome getBiome(int x,int y,int z) { return biomes.length==0?Biome.PLAINS:biomes[((y-min)>>2)*16+(z>>2)*4+(x>>2)]; }
    public double getRawBiomeTemperature(int x,int z) { return getRawBiomeTemperature(x,0,z); }
    public double getRawBiomeTemperature(int x,int y,int z) { return 0; }
    public boolean isSectionEmpty(int section) {
        for(int j=section*4096;j<(section+1)*4096;j++) if(!palette[cells[j]&65535].getMaterial().isAir()) return false;
        return true;
    }
    public boolean contains(BlockData d) { return Arrays.asList(palette).contains(d); }
    public boolean contains(Biome b) { return Arrays.asList(biomes).contains(b); }
}
