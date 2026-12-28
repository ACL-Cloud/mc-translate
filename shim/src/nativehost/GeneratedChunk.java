package nativehost;

import java.lang.reflect.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.*;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.material.MaterialData;

/** Private to one generation call. Blocks and quart biomes both run in Y,Z,X order. */
final class GeneratedChunk implements ChunkData, BiomeGrid {
    final int min, max;
    private final BlockData[] blocks;
    private final Biome[] biomes;
    private final Map<Material, BlockData> defaults = new EnumMap<>(Material.class);

    GeneratedChunk(World w) {
        min = w.getMinHeight();
        max = w.getMaxHeight();
        blocks = new BlockData[(max - min) * 256];
        biomes = new Biome[(max - min) * 4];
        Arrays.fill(biomes, Biome.PLAINS);
    }

    public int getMinHeight() { return min; }
    public int getMaxHeight() { return max; }
    private boolean inside(int x,int y,int z) { return (x|z) >= 0 && (x|z) < 16 && y >= min && y < max; }
    private int index(int x,int y,int z) { return (y-min)*256 + z*16 + x; }
    private int quart(int x,int y,int z) { return ((y-min)>>2)*16 + (z>>2)*4 + (x>>2); }
    public Biome getBiome(int x,int y,int z) { return biomes[quart(x,y,z)]; }
    public Biome getBiome(int x,int z) { return getBiome(x,0,z); }
    public void setBiome(int x,int y,int z,Biome b) { biomes[quart(x,y,z)] = b; }
    public void setBiome(int x,int z,Biome b) { for(int y=min;y<max;y+=4) setBiome(x,y,z,b); }

    private BlockData data(Material m) { return m == Material.AIR ? null : defaults.computeIfAbsent(m, k -> k.createBlockData()); }
    private BlockData at(int x,int y,int z) { return inside(x,y,z) ? blocks[index(x,y,z)] : null; }
    public Material getType(int x,int y,int z) { BlockData d=at(x,y,z); return d==null ? Material.AIR : d.getMaterial(); }
    public BlockData getBlockData(int x,int y,int z) { BlockData d=at(x,y,z); return d==null ? Material.AIR.createBlockData() : d.clone(); }
    public MaterialData getTypeAndData(int x,int y,int z) { return new MaterialData(getType(x,y,z)); }
    public byte getData(int x,int y,int z) { return getTypeAndData(x,y,z).getData(); }
    public int getHeight(HeightMap map,int x,int z) {
        for(int y=max-1;y>=min;y--) {
            Material m=getType(x,y,z);
            if(m.isAir()) continue;
            if(map.name().startsWith("OCEAN_FLOOR") && !m.isSolid()) continue;
            if(map==HeightMap.MOTION_BLOCKING_NO_LEAVES && m.name().endsWith("_LEAVES")) continue;
            return y;
        }
        return min-1;
    }
    public void setBlock(int x,int y,int z,Material m) { if(inside(x,y,z)) blocks[index(x,y,z)] = data(m); }
    public void setBlock(int x,int y,int z,MaterialData m) { setBlock(x,y,z,m.getItemType()); }
    public void setBlock(int x,int y,int z,BlockData d) { if(inside(x,y,z)) blocks[index(x,y,z)] = d.clone(); }
    public void setRegion(int x,int y,int z,int X,int Y,int Z,Material m) { fill(x,y,z,X,Y,Z,data(m)); }
    public void setRegion(int x,int y,int z,int X,int Y,int Z,MaterialData m) { setRegion(x,y,z,X,Y,Z,m.getItemType()); }
    public void setRegion(int x,int y,int z,int X,int Y,int Z,BlockData d) { fill(x,y,z,X,Y,Z,d.clone()); }
    private void fill(int x,int y,int z,int X,int Y,int Z,BlockData d) {
        x=Math.max(0,x); X=Math.min(16,X);
        if(x>=X) return;
        for(int j=Math.max(min,y);j<Math.min(max,Y);j++)
            for(int k=Math.max(0,z);k<Math.min(16,Z);k++) Arrays.fill(blocks,index(x,j,k),index(X,j,k),d);
    }

    /** Every section of `other` that has a block takes the place of ours. */
    void copySections(ChunkData other) {
        for(int from=min;from<max;from+=16) {
            BlockData[] cells=new BlockData[4096];
            boolean any=false;
            for(int i=0;i<4096;i++) {
                int x=i&15, z=i>>4&15, y=from+(i>>8);
                cells[i]=other instanceof GeneratedChunk c ? c.at(x,y,z) : other.getType(x,y,z)==Material.AIR ? null : other.getBlockData(x,y,z);
                any|=cells[i]!=null;
            }
            if(any) System.arraycopy(cells,0,blocks,index(0,from,0),4096);
        }
    }

    List<Object> encode() { return List.of(pack(blocks), pack(biomes)); }

    // One entry has no indices. Otherwise use one byte, or two big-endian bytes for large palettes.
    private static List<Object> pack(Object[] cells) {
        Map<String,Integer> palette = new LinkedHashMap<>();
        Map<Object,Integer> seen = new IdentityHashMap<>();
        byte[] bytes = null;
        int width=1;
        for(int i=0;i<cells.length;i++) {
            Integer id=seen.get(cells[i]);
            if(id==null) {
                String name = switch(cells[i]) {
                    case null -> "minecraft:air";
                    case Biome b -> b.getKey().getKey();
                    default -> ((BlockData)cells[i]).getAsString();
                };
                id=palette.computeIfAbsent(name, k -> palette.size());
                seen.put(cells[i],id);
                if(id==1 && bytes==null) bytes=new byte[cells.length];
                if(id==256 && width==1) {
                    byte[] wide=new byte[cells.length*2];
                    for(int j=0;j<i;j++) wide[2*j+1]=bytes[j];
                    bytes=wide;
                    width=2;
                }
                if(id>65535) throw new IllegalArgumentException("Too many block states");
            }
            if(width==2) bytes[2*i]=(byte)(id>>8);
            if(bytes!=null) bytes[(i+1)*width-1]=id.byteValue();
        }
        return List.of(List.copyOf(palette.keySet()), bytes==null ? new byte[0] : bytes);
    }

    // No adjacent chunks can be requested while the server is waiting for this one.
    LimitedRegion region(World w,int cx,int cz) {
        return (LimitedRegion)Proxy.newProxyInstance(LimitedRegion.class.getClassLoader(), new Class<?>[]{LimitedRegion.class}, (p,m,a) -> {
            if(m.isDefault()) return InvocationHandler.invokeDefault(p,m,a);
            String op=m.getName();
            switch(op) {
                case "getCenterChunkX": return cx;
                case "getCenterChunkZ": return cz;
                case "getBuffer": return 0;
                case "getWorld": return w;
                case "getTileEntities","getEntities","getLivingEntities": return List.of();
                case "toString": return "LimitedRegion["+cx+","+cz+"]";
                case "hashCode": return System.identityHashCode(p);
                case "equals": return p==a[0];
            }
            if(a==null || !(a[0] instanceof Location || a[0] instanceof Integer)) throw new UnsupportedOperationException(op);
            Location l=a[0] instanceof Location loc ? loc : null;
            boolean top=op.equals("getHighestBlockYAt");
            int x=(l==null?(int)a[0]:l.getBlockX())-cx*16;
            int y=top?min:l==null?(int)a[1]:l.getBlockY();
            int z=(l==null?(int)a[top?1:2]:l.getBlockZ())-cz*16;
            if(op.equals("isInRegion")) return inside(x,y,z);
            if(!inside(x,y,z)) throw new IllegalArgumentException("Outside generated chunk");
            Object last=a[a.length-1];
            switch(op) {
                case "getType": return getType(x,y,z);
                case "getBlockData": return getBlockData(x,y,z);
                case "getBlockState":
                    var state=new org.mockbukkit.mockbukkit.block.state.BlockStateMock(getType(x,y,z));
                    state.setBlockData(getBlockData(x,y,z));
                    return state;
                case "getBiome","getComputedBiome": return getBiome(x,y,z);
                case "getHighestBlockYAt": return getHeight(last instanceof HeightMap h ? h : HeightMap.MOTION_BLOCKING,x,z);
                case "setType": setBlock(x,y,z,(Material)last); break;
                case "setBlockData": setBlock(x,y,z,(BlockData)last); break;
                case "setBlockState": setBlock(x,y,z,((BlockState)last).getBlockData()); break;
                case "setBiome": setBiome(x,y,z,(Biome)last); break;
                default: throw new UnsupportedOperationException(op);
            }
            return null;
        });
    }
}
