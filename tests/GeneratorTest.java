package nativehost;

import java.util.*;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.generator.*;
import org.mockbukkit.mockbukkit.MockBukkit;

public class GeneratorTest {
    static final Thread main = Thread.currentThread();
    static void check(boolean b,String why) { if(!b) throw new AssertionError(why); }

    static class FakeWorld extends NWorld {
        int id, spawn;
        FakeWorld() { super(List.of("test",UUID.randomUUID().toString(),"minecraft:overworld",-64,320,123L)); }
        @Override void installGenerator(int i) { id=i; }
        @Override public boolean setSpawnLocation(Location l) { spawn=l.getBlockY(); return true; }
        @Override public boolean isChunkLoaded(int x,int z) { return false; }
        Object request(int x,int z,long timeout) throws Exception {
            return Generation.request(42,id,x,z,timeout).get(5,TimeUnit.SECONDS);
        }
    }

    static String cell(Object answer,int palette,int i) {
        List<?> data=(List<?>)((List<?>)answer).get(palette);
        List<?> names=(List<?>)data.get(0);
        byte[] bytes=(byte[])data.get(1);
        int n=names.size()==1 ? 0 : names.size()<=256 ? bytes[i]&255 : (bytes[i*2]&255)*256+(bytes[i*2+1]&255);
        return (String)names.get(n);
    }
    static String block(Object answer,int x,int y,int z) { return cell(answer,0,(y+64)*256+16*z+x); }

    static void test() throws Exception {
        var desc=new org.bukkit.plugin.PluginDescriptionFile("Terrain","1","Terrain");
        var plugin=new org.bukkit.plugin.java.JavaPlugin(new org.bukkit.plugin.java.JavaPluginLoader(Host.server),
                desc,new java.io.File("Terrain"),new java.io.File("Terrain.jar")) {
            @Override public ChunkGenerator getDefaultWorldGenerator(String name,String id) {
                check(name.equals("test") && id.equals("island"),"named generator");
                return new ChunkGenerator() {};
            }
        };
        Host.server.getPluginManagerMock().registerLoadedPlugin(plugin);
        Host.server.getPluginManager().enablePlugin(plugin);
        WorldCreator creator=new WorldCreator("test").generator("Terrain:island");
        check(creator.generator()!=null,"generator lookup");
        FakeWorld restored=new FakeWorld();
        Host.server.addWorld(restored);
        check(Host.server.createWorld(creator)==restored && restored.id!=0 && restored.generator==creator.generator(),"restored");
        Generation.detach(restored);
        Host.server.removeWorld(restored);
        FakeWorld primary=new FakeWorld();
        Host.server.addWorld(primary);
        var config=java.nio.file.Files.createTempFile("bukkit",".yml");
        try {
            java.nio.file.Files.writeString(config,"worlds:\n  test:\n    generator: Terrain:island\n");
            Host.server.configuredGenerators(config.toFile());
            check(primary.id!=0 && primary.generator!=null,"bukkit.yml");
        } finally { java.nio.file.Files.delete(config); }
        Generation.detach(primary);
        Host.server.removeWorld(primary);

        FakeWorld w=new FakeWorld();
        Host.server.addWorld(w);
        var order=new ArrayList<String>();
        var provider=new BiomeProvider() {
            public List<Biome> getBiomes(WorldInfo info) { return List.of(Biome.PLAINS,Biome.DESERT); }
            public Biome getBiome(WorldInfo info,int x,int y,int z) {
                check((x|y|z)%4==0,"quart");
                return x==-28 && y==64 && z==60 ? Biome.DESERT : Biome.PLAINS;
            }
        };
        var generator=new ChunkGenerator() {
            public BiomeProvider getDefaultBiomeProvider(WorldInfo info) { return provider; }
            public Location getFixedSpawnLocation(World world,Random r) { return new Location(world,0,81,0); }
            public int getBaseHeight(WorldInfo info,Random r,int x,int z,HeightMap map) { return 65; }
            public boolean shouldGenerateNoise() { order.add("flag"); return true; }
            public boolean shouldGenerateSurface(WorldInfo info,Random r,int x,int z) { order.add("flag2"); return false; }
            public void generateNoise(WorldInfo info,Random r,int x,int z,ChunkData d) {
                check(Thread.currentThread()!=main && Rpc.ANSWERING.get()==42,"request thread");
                check(info==w && x==-2 && z==3 && r.nextLong()==new Random(-2*341873128712L+3*132897987541L).nextLong(),"arguments");
                order.add("noise");
                d.setRegion(0,-64,0,16,63,16,Material.STONE);
            }
            public void generateSurface(WorldInfo info,Random r,int x,int z,ChunkData d) {
                order.add("surface");
                check(d.getType(15,62,15)==Material.STONE,"shared");
                d.setRegion(0,63,0,16,64,16,Material.DIRT);
            }
            public void generateBedrock(WorldInfo info,Random r,int x,int z,ChunkData d) {
                order.add("bedrock");
                d.setBlock(0,64,0,Material.BEDROCK);
            }
            public void generateCaves(WorldInfo info,Random r,int x,int z,ChunkData d) {
                order.add("caves");
                d.setBlock(1,61,2,Material.AIR);
            }
            public List<BlockPopulator> getDefaultPopulators(World world) {
                return List.of(new BlockPopulator() {
                    public void populate(WorldInfo info,Random r,int x,int z,LimitedRegion region) {
                        order.add("region");
                        check(region.getType(-32,64,48)==Material.BEDROCK,"region");
                        region.setType(-31,65,50,Material.GLASS);
                    }
                    public void populate(World world,Random r,Chunk c) {
                        check(Thread.currentThread()==main && c.getX()==-2 && c.getZ()==3,"main");
                        order.add("chunk");
                    }
                });
            }
        };
        Generation.attach(w,generator,null,true);
        check(w.spawn==81 && w.getHighestBlockYAt(2,3)==64,"spawn and height");
        Object a=w.request(-2,3,4000);
        check(a!=null && Generation.loaded(w,-2,3) && !Generation.loaded(w,-2,3),"once");
        check(order.equals(List.of("flag","noise","flag2","surface","bedrock","caves","region","chunk")),order.toString());
        check(block(a,15,-64,15).equals("minecraft:stone") && block(a,0,63,0).equals("minecraft:dirt"),"layers");
        check(block(a,0,64,0).equals("minecraft:bedrock") && block(a,1,64,0).equals("minecraft:air"),"bedrock");
        check(block(a,1,61,2).equals("minecraft:air") && block(a,1,65,2).equals("minecraft:glass"),"edits");
        check(cell(a,1,32*16+13).equals("desert") && cell(a,1,32*16+12).equals("plains"),"provider");
        var wide=new GeneratedChunk(w);
        var samples=Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && m.isBlock() && !m.isAir()).limit(260).toList();
        for(int i=0;i<samples.size();i++) wide.setBlock(i%16,-64+i/256,i/16%16,samples.get(i));
        var packed=wide.encode();
        for(int i:new int[]{0,1,255,256,259}) check(cell(packed,0,i).equals(samples.get(i).createBlockData().getAsString()),"wide "+i);
        Generation.detach(w);

        FakeWorld old=new FakeWorld();
        Generation.attach(old,new ChunkGenerator() {
            public ChunkData generateChunkData(World world,Random r,int x,int z,BiomeGrid grid) {
                grid.setBiome(0,0,Biome.OCEAN);
                ChunkData data=createChunkData(world);
                data.setBlock(0,64,0,Material.BEDROCK);
                return data;
            }
            public void generateNoise(WorldInfo info,Random r,int x,int z,ChunkData d) { throw new AssertionError(); }
            public Location getFixedSpawnLocation(World world,Random r) { throw new AssertionError(); }
        },provider,false);
        Object b=old.request(-2,3,4000);
        check(block(b,0,64,0).equals("minecraft:bedrock") && cell(b,1,0).equals("ocean") && cell(b,1,32*16+13).equals("desert"),"old");
        Generation.detach(old);

        FakeWorld bad=new FakeWorld();
        CountDownLatch interrupted=new CountDownLatch(1);
        Generation.attach(bad,new ChunkGenerator() {
            public void generateNoise(WorldInfo info,Random r,int x,int z,ChunkData d) {
                if(x==0) throw new IllegalStateException("expected failure");
                if(x==1) try { Thread.sleep(10000); } catch(InterruptedException e) { interrupted.countDown(); }
            }
        },null,false);
        check(bad.request(0,0,4000)==null,"failure");
        check(bad.request(1,0,100)==null && interrupted.await(2,TimeUnit.SECONDS),"timeout");
        for(Object p:(List<?>)bad.request(2,0,4000)) check(((byte[])((List<?>)p).get(1)).length==0,"empty");
        Generation.detach(bad);
    }

    public static void main(String[] args) throws Exception {
        Host.server=new org.bukkit.craftbukkit.CraftServer(List.of("test","26.4.1",20,25565,8,8,false));
        MockBukkit.mock(Host.server);
        try { test(); System.out.println("GeneratorTest OK"); }
        finally { MockBukkit.unmock(); }
    }
}
