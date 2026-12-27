package nativehost;

import java.util.function.Consumer;
import static nativehost.Convert.*;

import java.util.function.*;
import java.util.Random;
import java.util.Locale;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.*;
import org.bukkit.block.BlockFace;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import io.papermc.paper.math.Position;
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
    /** The dimension clients are told, and the name of the world of its own. */
    final NamespacedKey dimension;
    private final NamespacedKey key;
    org.bukkit.WorldType type = org.bukkit.WorldType.NORMAL;
    boolean structures = true;
    org.bukkit.generator.ChunkGenerator generator;
    void installGenerator(int id) { Host.call("w.generator",name,id); }
    org.bukkit.generator.BiomeProvider provider;
    private final List<org.bukkit.generator.BlockPopulator> populators = new java.util.concurrent.CopyOnWriteArrayList<>();
    @Override public List<org.bukkit.generator.BlockPopulator> getPopulators() { return populators; }
    @Override public org.bukkit.generator.BiomeProvider getBiomeProvider() { return provider; }
    private final long seed;

    /** name, uuid, dimension, min y, max y, seed. */
    protected NWorld(List<Object> d) {
        super(Material.AIR, Biome.PLAINS, i(d.get(3)), i(d.get(4)), 0);
        name = (String) d.get(0);
        uuid = UUID.fromString((String) d.get(1));
        dimension = NamespacedKey.fromString((String) d.get(2));
        seed = ((Number) d.get(5)).longValue();
        String k = dimension.getKey(), base = Host.server.getWorlds().isEmpty() ? name : Host.server.getWorlds().getFirst().getName();
        key = name.equals(base) || name.equals(base + "_nether") || name.equals(base + "_the_end") ? dimension : NamespacedKey.minecraft(name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._/-]", "_"));
        setEnvironment(k.contains("nether") ? Environment.NETHER : k.contains("end") ? Environment.THE_END : Environment.NORMAL);
    }

    @Override public String getName() { return name; }
    @Override public org.bukkit.WorldType getWorldType() { return type; }
    @Override public boolean canGenerateStructures() { return structures; }
    @Override public org.bukkit.generator.ChunkGenerator getGenerator() { return generator; }
    @Override public java.nio.file.Path getWorldPath() { return Host.server.getLevelDirectory().resolve("dimensions").resolve(key.getNamespace()).resolve(key.getKey()); }
    @Override public java.io.File getWorldFolder() { return getWorldPath().toFile(); }
    @Override public UUID getUID() { return uuid; }
    @Override public NamespacedKey getKey() { return key; }
    @Override public net.kyori.adventure.key.Key key() { return key; }
    @Override public long getSeed() { return seed; }
    @Override public BlockMock createBlock(Coordinate c) { return new org.bukkit.craftbukkit.block.CraftBlock(this, c.x, c.y, c.z); }
    @Override public BlockMock getBlockAt(Coordinate c) { return new org.bukkit.craftbukkit.block.CraftBlock(this, c.x, c.y, c.z); }
    @Override public BlockMock getBlockAt(int x, int y, int z) { return new org.bukkit.craftbukkit.block.CraftBlock(this, x, y, z); }
    /** The server keeps this height until it knows better; the original one looks for the ground when it makes the world. */
    private static final int UNKNOWN_SPAWN = 200;
    private Integer ground;
    @Override public Location getSpawnLocation() {
        Location l = place(Host.call("w.spawn", name));
        // A block, not its middle.
        l.setX(l.getBlockX()); l.setZ(l.getBlockZ());
        if (l.getY() != UNKNOWN_SPAWN) return l;
        if (ground == null) {
            int x = l.getBlockX(), z = l.getBlockZ(), y = getHighestBlockYAt(l) + 1;
            if (getEnvironment() == Environment.NETHER) for (y = 32; y < 120 && !(getBlockAt(x, y, z).isEmpty() && getBlockAt(x, y + 1, z).isEmpty() && getBlockAt(x, y - 1, z).isSolid()); ) y++;
            ground = y;
        }
        l.setY(ground);
        return l;
    }
    @Override public boolean setSpawnLocation(Location l) { Host.call("w.setspawn", name, l.getBlockX(), l.getBlockY(), l.getBlockZ(), l.getYaw(), l.getPitch()); return true; }
    @Override public boolean setSpawnLocation(int x, int y, int z) { return setSpawnLocation(new Location(this, x, y, z)); }
    @Override public int getHighestBlockYAt(int x, int z) { return generator==null ? i(Host.call("w.top", name, x, z)) : getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING); }
    @Override public int getHighestBlockYAt(Location l) { return getHighestBlockYAt(l.getBlockX(), l.getBlockZ()); }
    @Override public Block getHighestBlockAt(int x, int z) { return getBlockAt(x, getHighestBlockYAt(x, z), z); }
    @Override public Block getHighestBlockAt(Location l) { return getHighestBlockAt(l.getBlockX(), l.getBlockZ()); }
    @Override public long getTime() { return ((Number) Host.call("w.time", name)).longValue() % 24000L; }
    @Override public void setTime(long t) { long now=getFullTime(); setFullTime(now+Math.floorMod(t-now,24000L)); }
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
    private static final java.util.concurrent.ExecutorService CHUNKS = java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "host-chunks"); t.setDaemon(true); return t; });
    @Override public java.util.concurrent.CompletableFuture<Chunk> getChunkAtAsync(int x, int z, boolean gen, boolean urgent) {
        if (isChunkLoaded(x, z)) return java.util.concurrent.CompletableFuture.completedFuture(getChunkAt(x, z));
        var done = new java.util.concurrent.CompletableFuture<Chunk>();
        CHUNKS.execute(() -> {
            try {
                boolean there = b(Host.call("w.make", name, x, z, gen));
                Host.later(() -> done.complete(there ? getChunkAt(x, z) : null));
            } catch (Throwable t) { Host.later(() -> done.completeExceptionally(t)); }
        });
        return done;
    }
    @Override public void getChunksAtAsync(int minX, int minZ, int maxX, int maxZ, boolean urgent, Runnable then) {
        var all = new ArrayList<java.util.concurrent.CompletableFuture<Chunk>>();
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) all.add(getChunkAtAsync(x, z, true, urgent));
        java.util.concurrent.CompletableFuture.allOf(all.toArray(new java.util.concurrent.CompletableFuture[0])).thenRun(then);
    }
    @Override public WorldBorderMock getWorldBorder() { if (border == null) border = new NBorder(this); return border; }
    private NBorder border;
    @Override public Difficulty getDifficulty() { return Difficulty.valueOf((String) Host.call("w.difficulty", name)); }
    @Override public void playSound(Location l, Sound s, float v, float p) { playSound(l, s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, String s, float v, float p) { playSound(l, s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, Sound s, SoundCategory c, float v, float p) { playSound(l, org.bukkit.Registry.SOUNDS.getKey(s).getKey(), c, v, p); }
    @Override public void playSound(Entity e, Sound s, SoundCategory c, float v, float p) { playSound(e.getLocation(), s, c, v, p); }
    @Override public void playSound(Entity e, Sound s, float v, float p) { playSound(e.getLocation(), s, v, p); }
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

    @Override public List<Entity> getEntities() { return NEntityLink.entities(Host.call("w.entities",name)); }
    @Override public int getEntityCount() { return getEntities().size(); }
    @Override public Entity getEntity(UUID id) {
        Entity e=Host.server.getEntity(id);
        return e!=null && e.getWorld()==this ? e : null;
    }
    private static List<Double> coords(Vector v) { return List.of(v.getX(),v.getY(),v.getZ()); }
    @Override public Collection<Entity> getNearbyEntities(BoundingBox box,Predicate<? super Entity> filter) {
        var result=NEntityLink.entities(Host.call("w.near",name,coords(box.getMin()),coords(box.getMax())));
        if(filter!=null) result.removeIf(filter.negate());
        return result;
    }
    @Override public Collection<Entity> getNearbyEntities(BoundingBox box) { return getNearbyEntities(box,null); }
    @Override public Collection<Entity> getNearbyEntities(Location l,double x,double y,double z) { return getNearbyEntities(BoundingBox.of(l,x,y,z)); }
    @Override public Entity spawnEntity(Location l,EntityType type) { return spawnEntity(l,type,true); }
    @Override public Entity spawnEntity(Location l,EntityType type,boolean randomize) {
        if(type==EntityType.PLAYER || type==EntityType.UNKNOWN) return null;
        return summon(l,type,UUID.randomUUID());
    }
    /** An entity of the game under an id of the plugin's choice, for plugins that know theirs by it. */
    public Entity summon(Location l,EntityType type,UUID id) {
        return NEntityLink.entity(Host.call("w.summon",name,place(l),type.getKey().getKey(),id.toString()));
    }
    @Override public <T extends LivingEntity> T spawn(Location l,Class<T> cls,SpawnReason reason,boolean randomize,Consumer<? super T> init) {
        return spawn(l,cls,init,reason,randomize,true);
    }
    @Override public <T extends Entity> T spawn(Location l,Class<T> cls,Consumer<? super T> init,SpawnReason reason,boolean randomize,boolean event) {
        EntityType type=cls==Boat.class?EntityType.OAK_BOAT:null;
        for(var t:EntityType.values()) if(t.getEntityClass()==cls) { type=t; break; }
        if(type==null) return null;
        T entity=cls.cast(spawnEntity(l,type,randomize));
        if(entity!=null && init!=null) try { init.accept(entity); } finally { NEntityLink.flush(); }
        return entity;
    }
    private Item drop(Location l,ItemStack s,boolean natural,Consumer<? super Item> init) {
        Item e=(Item)NEntityLink.entity(Host.call("w.drop",name,place(l),item(s),natural));
        if(e!=null && init!=null) try { init.accept(e); } finally { NEntityLink.flush(); }
        return e;
    }
    @Override public Item dropItem(Location l,ItemStack s) { return drop(l,s,false,null); }
    @Override public Item dropItem(Location l,ItemStack s,Consumer<? super Item> c) { return drop(l,s,false,c); }
    @Override public Item dropItemNaturally(Location l,ItemStack s) { return drop(l,s,true,null); }
    @Override public Item dropItemNaturally(Location l,ItemStack s,Consumer<? super Item> c) { return drop(l,s,true,c); }
    @Override public LightningStrike strikeLightning(Location l) { return (LightningStrike)NEntityLink.entity(Host.call("w.lightning",name,place(l),false)); }
    @Override public LightningStrike strikeLightningEffect(Location l) { return (LightningStrike)NEntityLink.entity(Host.call("w.lightning",name,place(l),true)); }
    @Override public boolean createExplosion(Location l,float power,boolean fire,boolean blocks) { return b(Host.call("w.explode",name,place(l),power,fire,blocks)); }
    @Override public boolean createExplosion(Location l,float power,boolean fire) { return createExplosion(l,power,fire,true); }
    @Override public boolean createExplosion(Location l,float power) { return createExplosion(l,power,false); }
    @Override public boolean createExplosion(Location l,float power,boolean fire,boolean blocks,Entity source) { return createExplosion(l,power,fire,blocks); }
    @Override public boolean createExplosion(Entity source,Location l,float power,boolean fire,boolean blocks) { return createExplosion(l,power,fire,blocks); }
    @Override public boolean createExplosion(Entity source,Location l,float power,boolean fire,boolean blocks,boolean exclude) { return createExplosion(l,power,fire,blocks); }
    @Override public boolean createExplosion(double x,double y,double z,float power) { return createExplosion(new Location(this,x,y,z),power); }
    @Override public boolean createExplosion(double x,double y,double z,float power,boolean fire) { return createExplosion(new Location(this,x,y,z),power,fire); }
    @Override public boolean createExplosion(double x,double y,double z,float power,boolean fire,boolean blocks) { return createExplosion(new Location(this,x,y,z),power,fire,blocks); }
    @Override public boolean createExplosion(double x,double y,double z,float power,boolean fire,boolean blocks,Entity source) { return createExplosion(x,y,z,power,fire,blocks); }
    @Override public <T> void spawnParticle(Particle particle,List<Player> receivers,Player source,double x,double y,double z,int count,double ox,double oy,double oz,double sx,double sy,double sz,T data,boolean force,Particle.RandomizationType randomization) {
        if(receivers!=null && receivers.isEmpty()) return;
        Host.cast("w.particles",name,place(new Location(this,x,y,z)),particle.getKey().getKey(),List.of(ox,oy,oz),sx,count,force);
    }

    @Override public int getHighestBlockYAt(int x,int z,HeightMap map) {
        if(generator!=null && !isChunkLoaded(x>>4,z>>4)) {
            try { return generator.getBaseHeight(this,Generation.random(x>>4,z>>4),x,z,map)-1; }
            catch(UnsupportedOperationException ignored) {}
        }
        return i(Host.call("w.topmap",name,x,z,map.name()));
    }
    @Override public int getHighestBlockYAt(Location l,HeightMap map) { return getHighestBlockYAt(l.getBlockX(),l.getBlockZ(),map); }
    @Override public Block getHighestBlockAt(int x,int z,HeightMap map) { return getBlockAt(x,getHighestBlockYAt(x,z,map),z); }
    @Override public Block getHighestBlockAt(Location l,HeightMap map) { return getHighestBlockAt(l.getBlockX(),l.getBlockZ(),map); }
    static Biome biome(Object key) {
        Biome v=Registry.BIOME.get(NamespacedKey.minecraft((String)key));
        return v==null ? Biome.PLAINS : v;
    }
    @Override public Biome getBiome(int x,int y,int z) { return biome(Host.call("w.biome",name,x,y,z)); }
    @Override public Biome getComputedBiome(int x,int y,int z) { return getBiome(x,y,z); }
    @Override public Biome getBiome(int x,int z) { return getBiome(x,0,z); }
    @Override public Biome getBiome(Location l) { return getBiome(l.getBlockX(),l.getBlockY(),l.getBlockZ()); }
    @Override public void setBiome(int x,int y,int z,Biome v) { Host.call("w.setbiome",name,x,y,z,v.getKey().getKey()); }
    @Override public void setBiome(Location l,Biome v) { setBiome(l.getBlockX(),l.getBlockY(),l.getBlockZ(),v); }
    @Override public void setBiome(int x,int z,Biome v) { for(int y=getMinHeight();y<getMaxHeight();y+=4) setBiome(x,y,z,v); }
    @Override public void playEffect(Location l,Effect effect,int data,int radius) { super.playEffect(l,effect,data,radius); show(l,effect,data,radius); }
    @Override public <T> void playEffect(Location l,Effect effect,T data,int radius) { Object d=NView.data(effect,data); super.playEffect(l,effect,d,radius); show(l,effect,d,radius); }
    private void show(Location l,Effect effect,Object data,int radius) {
        byte[] packet=NView.effect(l,effect,data);
        for(Player p:getPlayers()) if(p.getLocation().distanceSquared(l)<=radius*radius) Packets.send(p,packet);
    }
    @Override public int getSeaLevel() { return i(Host.call("w.sea",name)); }
    @Override public long getGameTime() { return ((Number)Host.call("w.age",name)).longValue(); }
    @Override public void setGameTime(long t) { Host.call("w.setage",name,t); }
    @Override public int getWeatherDuration() { return i(Host.call("w.rainlength",name)); }
    @Override public void setWeatherDuration(int t) { Host.call("w.setrainlength",name,t); }
    @Override public int getThunderDuration() { return i(Host.call("w.thunderlength",name)); }
    @Override public void setThunderDuration(int t) { Host.call("w.setthunderlength",name,t); }
    @Override public int getClearWeatherDuration() { return i(Host.call("w.clearlength",name)); }
    @Override public void setClearWeatherDuration(int t) { Host.call("w.setclearlength",name,t); }
    @Override public void setDifficulty(Difficulty d) { Host.call("w.setdifficulty",name,d.name()); }
    @Override public void save() { Host.call("w.save",name); }
    @Override public void save(boolean flush) { save(); }
    @Override public <T> T getGameRuleValue(GameRule<T> rule) {
        Object v=Host.call("w.rule",name,rule.getKey().getKey());
        if(v==null) return super.getGameRuleValue(rule);
        return shimLegacyValue(v instanceof Number ? Integer.valueOf(i(v)) : v,rule);
    }
    @Override public <T> boolean setGameRule(GameRule<T> rule,T v) {
        // Defaults set while this object is being made: the server has its own.
        if(name==null) return true;
        Object value=convertLegacyValue(rule,v);
        return Boolean.TRUE.equals(Host.call("w.setrule",name,rule.getKey().getKey(),value));
    }
    @Override public boolean isChunkGenerated(int x,int z) { return b(Host.call("w.generated",name,x,z)); }
    @Override public boolean isChunkForceLoaded(int x,int z) { return b(Host.call("w.forced",name,x,z)); }
    @Override public void setChunkForceLoaded(int x,int z,boolean v) { Host.call("w.setforced",name,x,z,v); }
    private List<Chunk> chunks(String op) {
        List<Chunk> chunks=new ArrayList<>();
        for(Object v:list(Host.call(op,name))) chunks.add(new NChunk(this,i(list(v).get(0)),i(list(v).get(1))));
        return chunks;
    }
    @Override public Chunk[] getLoadedChunks() { return chunks("w.chunks").toArray(Chunk[]::new); }
    @Override public Collection<Chunk> getForceLoadedChunks() { return chunks("w.forcedchunks"); }
    private static Vector vector(Object v) { var p=list(v); return new Vector(d(p.get(0)),d(p.get(1)),d(p.get(2))); }
    private static Vector start(Position p) { return new Vector(p.x(),p.y(),p.z()); }
    @Override public RayTraceResult rayTraceBlocks(Position p,Vector dir,double max,FluidCollisionMode fluid,boolean ignore,Predicate<? super Block> test) {
        if(max<0 || dir.isZero()) return null;
        Vector origin=start(p), unit=dir.clone().normalize(), end=origin.clone().add(unit.clone().multiply(max));
        if(Events.SHOW) System.err.println("ray "+origin+" "+unit+" "+max+" "+Host.call("w.rayblock",name,coords(origin),coords(end),false));
        Vector from=origin.clone();
        while(from.distanceSquared(origin)<=max*max) {
            Object value=Host.call("w.rayblock",name,coords(from),coords(end),!ignore && fluid!=FluidCollisionMode.NEVER);
            if(value==null) return null;
            var r=list(value);
            Block block=getBlockAt(i(r.get(1)),i(r.get(2)),i(r.get(3)));
            Vector hit=vector(r.get(0));
            if((test==null || test.test(block)) && (!ignore || !block.isPassable()))
                return new RayTraceResult(hit,block,BlockFace.valueOf(((String)r.get(4)).toUpperCase(Locale.ROOT)));
            double exit=Double.POSITIVE_INFINITY;
            for(int axis=0;axis<3;axis++) {
                double speed=coords(unit).get(axis);
                if(speed!=0) exit=Math.min(exit,(coords(block.getLocation().toVector()).get(axis)+(speed>0?1:0)-coords(from).get(axis))/speed);
            }
            if(exit<0 || !Double.isFinite(exit)) break;
            from.add(unit.clone().multiply(exit+1e-6));
        }
        return null;
    }
    @Override public RayTraceResult rayTraceEntities(Position p,Vector dir,double max,double size,Predicate<? super Entity> test) {
        if(max<0 || dir.isZero()) return null;
        Vector from=start(p),end=from.clone().add(dir.clone().normalize().multiply(max));
        RayTraceResult best=null;
        if(size!=0) {
            for(Entity e:getNearbyEntities(BoundingBox.of(from,end).expand(Math.max(0,size)+1e-6),test)) {
                var hit=e.getBoundingBox().expand(size).rayTrace(from,dir,max);
                if(hit!=null && (best==null || hit.getHitPosition().distanceSquared(from)<best.getHitPosition().distanceSquared(from)))
                    best=new RayTraceResult(hit.getHitPosition(),e,hit.getHitBlockFace());
            }
        } else for(Object hit:list(Host.call("w.rayentities",name,coords(from),coords(end)))) {
            var r=list(hit);
            Entity e=NEntityLink.entity(r.get(1));
            Vector point=vector(r.get(0));
            if(e!=null && (test==null || test.test(e)) && (best==null || point.distanceSquared(from)<best.getHitPosition().distanceSquared(from)))
                best=new RayTraceResult(point,e);
        }
        return best;
    }
    @Override public RayTraceResult rayTrace(Position p,Vector dir,double max,FluidCollisionMode fluid,boolean ignore,double size,Predicate<? super Entity> test,Predicate<? super Block> blocks) {
        var block=rayTraceBlocks(p,dir,max,fluid,ignore,blocks);
        var entity=rayTraceEntities(p,dir,block==null?max:block.getHitPosition().distance(start(p)),size,test);
        return entity==null?block:entity;
    }
    @Override public RayTraceResult rayTrace(Location p,Vector d,double m,FluidCollisionMode f,boolean ignore,double s,Predicate<? super Entity> t) { return rayTrace(p,d,m,f,ignore,s,t,null); }
    @Override public RayTraceResult rayTraceBlocks(Location p,Vector d,double m) { return rayTraceBlocks(p,d,m,FluidCollisionMode.NEVER); }
    @Override public RayTraceResult rayTraceBlocks(Location p,Vector d,double m,FluidCollisionMode f) { return rayTraceBlocks(p,d,m,f,false); }
    @Override public RayTraceResult rayTraceBlocks(Location p,Vector d,double m,FluidCollisionMode f,boolean ignore) { return rayTraceBlocks(p,d,m,f,ignore,null); }
    @Override public RayTraceResult rayTraceEntities(Location p,Vector d,double m) { return rayTraceEntities(p,d,m,0,null); }
    @Override public RayTraceResult rayTraceEntities(Location p,Vector d,double m,double s) { return rayTraceEntities(p,d,m,s,null); }
    @Override public RayTraceResult rayTraceEntities(Location p,Vector d,double m,Predicate<? super Entity> test) { return rayTraceEntities(p,d,m,0,test); }
    @Override public RayTraceResult rayTraceEntities(Location p,Vector d,double m,double s,Predicate<? super Entity> test) { return rayTraceEntities((Position)p,d,m,s,test); }
}
