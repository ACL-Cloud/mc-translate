package nativehost;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.generator.*;
import org.bukkit.generator.ChunkGenerator.*;

final class Generation {
    private static final AtomicInteger ids = new AtomicInteger();
    private static final Map<Integer,NWorld> worlds = new ConcurrentHashMap<>();
    private static final ThreadPoolExecutor workers = new ThreadPoolExecutor(4,4,0,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(256), Thread.ofPlatform().daemon().name("host-worldgen-",0).factory());
    private static final ScheduledThreadPoolExecutor timer = new ScheduledThreadPoolExecutor(1,
        Thread.ofPlatform().daemon().name("host-worldgen-timeout").factory());
    static { timer.setRemoveOnCancelPolicy(true); }
    private record Pending(NWorld world,int x,int z) {}
    private static final Set<Pending> pending = ConcurrentHashMap.newKeySet();

    /** Worlds the server is opening: it may ask for their first chunks before we have them. */
    private static final Map<Integer,CompletableFuture<NWorld>> coming = new ConcurrentHashMap<>();
    static int reserve() {
        int id=ids.incrementAndGet();
        coming.put(id,new CompletableFuture<>());
        return id;
    }

    static void attach(NWorld w, ChunkGenerator g, BiomeProvider provider, boolean fresh) { attach(w,g,provider,fresh,null,false); }
    /** `had`: the server knows already that `reserved` makes this world. */
    static void attach(NWorld w, ChunkGenerator g, BiomeProvider provider, boolean fresh, Integer reserved, boolean had) {
        if(g==null || w.generator!=null) return;
        w.provider=provider!=null ? provider : g.getDefaultBiomeProvider(w);
        w.getPopulators().addAll(g.getDefaultPopulators(w));
        w.generator=g;
        int id=reserved!=null ? reserved : ids.incrementAndGet();
        worlds.put(id,w);
        var waiting=coming.remove(id);
        if(waiting!=null) waiting.complete(w);
        if(!had) w.installGenerator(id);
        if(fresh) {
            Location fixed=g.getFixedSpawnLocation(w,new Random(w.getSeed()));
            if(fixed!=null) w.setSpawnLocation(fixed);
        }
    }

    static void detach(NWorld w) {
        worlds.values().removeIf(v -> v==w);
        pending.removeIf(p -> p.world==w);
    }

    static CompletableFuture<Object> request(int parent,int id,int x,int z,long millis) {
        var result=new CompletableFuture<Object>();
        var opening=coming.get(id);
        NWorld known=worlds.get(id);
        if(known==null && opening==null) return CompletableFuture.completedFuture(null);
        FutureTask<Void> task=new FutureTask<>(() -> {
            Rpc.ANSWERING.set(parent);
            NWorld w=known;
            try {
                if(w==null) w=opening.get(millis,TimeUnit.MILLISECONDS);
                Object answer=generate(w,x,z);
                if(w.getPopulators().stream().anyMatch(Generation::legacy) && worlds.get(id)==w) {
                    Pending key=new Pending(w,x,z);
                    pending.add(key);
                    if(!result.complete(answer)) pending.remove(key);
                } else result.complete(answer);
            } catch(Throwable t) {
                if(result.complete(null)) Main.log.log(Level.SEVERE,"Generating "+(w==null ? "a world" : w.getName())+" "+x+","+z,t);
            } finally { Rpc.ANSWERING.remove(); }
            return null;
        });
        var deadline=timer.schedule(() -> {
            if(result.complete(null)) {
                task.cancel(true);
                workers.remove(task);
                Main.log.severe("Generation timed out for "+(known==null ? "a new world" : known.getName())+" "+x+","+z);
            }
        },millis,TimeUnit.MILLISECONDS);
        result.whenComplete((v,e) -> deadline.cancel(false));
        try { workers.execute(task); }
        catch(RejectedExecutionException e) { result.complete(null); Main.log.severe("Generation queue full"); }
        return result;
    }

    private static boolean legacy(BlockPopulator p) {
        try { return p.getClass().getMethod("populate",World.class,Random.class,Chunk.class).getDeclaringClass()!=BlockPopulator.class; }
        catch(NoSuchMethodException e) { throw new AssertionError(e); }
    }

    // ChunkPopulate carries no world and ChunkLoad has no new flag. Only generated chunks qualify.
    static boolean loaded(NWorld w,int x,int z) {
        if(!pending.remove(new Pending(w,x,z))) return false;
        Random r=new Random(w.getSeed());
        long a=r.nextLong()/2*2+1, b=r.nextLong()/2*2+1;
        r.setSeed((x*a+z*b)^w.getSeed());
        for(var p:w.getPopulators()) if(legacy(p)) {
            try { p.populate(w,r,w.getChunkAt(x,z)); }
            catch(Throwable t) { Main.log.log(Level.SEVERE,"Populating "+w.getName()+" "+x+","+z,t); }
        }
        return true;
    }

    private static Iterator<Pending> scan=Collections.emptyIterator();
    static void tick() {
        if(!scan.hasNext()) scan=pending.iterator();
        for(int i=0;i<32 && scan.hasNext();i++) {
            Pending p=scan.next();
            if(pending.contains(p) && p.world.isChunkLoaded(p.x,p.z)) loaded(p.world,p.x,p.z);
        }
    }

    static Random random(int x,int z) { return new Random(x*341873128712L+z*132897987541L); }

    private static Random decoration(long seed,int x,int z) {
        Random r=new Random(seed);
        r.setSeed((x*(r.nextLong()|1)+z*(r.nextLong()|1))^seed);
        return r;
    }

    static Object generate(NWorld w,int x,int z) throws ReflectiveOperationException {
        ChunkGenerator g=w.generator;
        GeneratedChunk data=new GeneratedChunk(w);
        if(w.provider!=null) for(int y=data.min;y<data.max;y+=4)
            for(int k=0;k<16;k+=4) for(int i=0;i<16;i+=4)
                data.setBiome(i,y,k,w.provider.getBiome(w,x*16+i,y,z*16+k));
        // Only a separate WASM worker can route a stage back to vanilla.
        g.shouldGenerateStructures(w,random(x,z),x,z);
        g.shouldGenerateNoise(w,random(x,z),x,z);
        boolean old=g.getClass().getMethod("generateChunkData",World.class,Random.class,int.class,int.class,BiomeGrid.class).getDeclaringClass()!=ChunkGenerator.class;
        // A generator of the first kind may also have the newer steps: they come before its own blocks.
        g.generateNoise(w,random(x,z),x,z,data);
        g.shouldGenerateSurface(w,random(x,z),x,z);
        Random surface=random(x,z);
        g.generateSurface(w,surface,x,z,data);
        g.generateBedrock(w,surface,x,z,data);
        if(old) {
            ChunkData returned;
            if(g.isParallelCapable()) returned=g.generateChunkData(w,random(x,z),x,z,data);
            else synchronized(g) { returned=g.generateChunkData(w,random(x,z),x,z,data); }
            if(returned!=data) data.copySections(returned);
        }
        g.shouldGenerateCaves(w,random(x,z),x,z);
        g.generateCaves(w,decoration(w.getSeed(),x,z),x,z,data);
        g.shouldGenerateDecorations(w,random(x,z),x,z);
        if(!w.getPopulators().isEmpty()) {
            LimitedRegion region=data.region(w,x,z);
            for(var p:w.getPopulators()) {
                p.populate(w,decoration(w.getSeed(),x*16,z*16),x,z,region);
            }
        }
        g.shouldGenerateMobs(w,random(x,z),x,z);
        return data.encode();
    }
}
