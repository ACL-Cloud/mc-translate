package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.api.adapters.*;
import io.lumine.mythic.api.mobs.MobSpawnCategory;
import io.lumine.mythic.api.spawning.MythicSpawnState;
import io.lumine.mythic.api.volatilecode.VolatileCodeHandler;
import io.lumine.mythic.api.volatilecode.handlers.*;
import io.lumine.mythic.api.volatilecode.virtual.*;
import io.lumine.mythic.bukkit.BukkitAdapter;
import java.util.*;
import java.util.function.Predicate;
import nativehost.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.*;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class Terrain implements VolatileWorldHandler,VolatileBlockHandler,VolatileSpawningHandler,VolatileCompatibilityHandler {
    private final Map<String,AbstractBiome> biomes=new LinkedHashMap<>();
    private final Map<String,AbstractStructure> structures=new LinkedHashMap<>();
    public Terrain() {
        for (Biome b : Registry.BIOME) {
            String key=b.getKey().toString();
            biomes.put(key,new AbstractBiome(key) { public String getType() { return key; } });
        }
        if (Registry.STRUCTURE==null) return;
        for (var s : Registry.STRUCTURE) {
            String key=Registry.STRUCTURE.getKeyOrThrow(s).toString();
            structures.put(key,new AbstractStructure(key) {});
        }
    }
    private static String key(String name) {
        String id=name.toLowerCase(Locale.ROOT);
        return id.contains(":") ? id : "minecraft:"+id;
    }
    public Optional<AbstractBiome> getBiome(String name) { return Optional.ofNullable(biomes.get(key(name))); }
    public AbstractBiome getBiome(AbstractLocation pos) { var l=adapt(pos); return biomes.get(l.getWorld().getBiome(l).getKey().toString()); }
    public Collection<AbstractBiome> getBiomes() { return biomes.values(); }
    public Optional<AbstractStructure> getStructure(String name) { return Optional.ofNullable(structures.get(key(name))); }
    public Collection<AbstractStructure> getStructures() { return structures.values(); }
    public Collection<AbstractStructure> getStructures(AbstractLocation pos) {
        var l=adapt(pos);
        try {
            return l.getWorld().getStructures(l.getBlockX()>>4,l.getBlockZ()>>4).stream()
                .filter(s -> s.getBoundingBox().contains(l.toVector())).map(s -> structures.get(Registry.STRUCTURE.getKeyOrThrow(s.getStructure()).toString()))
                .filter(Objects::nonNull).toList();
        } catch (UnsupportedOperationException ignored) { return List.of(); }
    }
    public float getDifficultyScale(AbstractLocation l) { return adapt(l).getWorld().getDifficulty().ordinal(); }
    public boolean isChunkLoaded(AbstractWorld w,int x,int z) { return adapt(w).isChunkLoaded(x,z); }
    public Entity[] getLoadedChunkEntities(AbstractWorld w,int x,int z) {
        return isChunkLoaded(w,x,z) ? adapt(w).getChunkAt(x,z,false).getEntities() : new Entity[0];
    }
    public int getEntitiesInChunk(AbstractWorld w,int x,int z) { return getLoadedChunkEntities(w,x,z).length; }
    public Collection<AbstractEntity> getEntities(AbstractWorld w) { return adapt(w).getEntities().stream().map(BukkitAdapter::adapt).toList(); }
    public Collection<AbstractEntity> getLivingEntities(AbstractWorld w) {
        return adapt(w).getEntities().stream().filter(LivingEntity.class::isInstance).map(BukkitAdapter::adapt).toList();
    }
    public Collection<AbstractPlayer> getPlayers(AbstractWorld w) { return adapt(w).getPlayers().stream().map(BukkitAdapter::adapt).toList(); }
    public Collection<AbstractEntity> getEntitiesNearLocation(AbstractLocation l,double radius,Predicate<AbstractEntity> filter) {
        return getEntitiesNearLocation(l,radius,null,null,filter);
    }
    public Collection<AbstractEntity> getEntitiesNearLocation(AbstractLocation l,double r,Double low,Double high,Predicate<AbstractEntity> filter) {
        var p=adapt(l);
        var w=p.getWorld();
        if (!Double.isFinite(p.getX()+p.getZ()+r)) return List.of();
        var box=new BoundingBox(p.getX()-r,low==null?w.getMinHeight():low,p.getZ()-r,
                                p.getX()+r,high==null?w.getMaxHeight():high,p.getZ()+r);
        return w.getNearbyEntities(box).stream().map(BukkitAdapter::adapt).filter(e -> filter==null || filter.test(e)).toList();
    }
    public RayTraceResult rayTraceBlock(AbstractLocation a,AbstractLocation b,FluidCollisionMode fluid,boolean ignore) {
        Location start=adapt(a);
        Vector v=adapt(b).toVector().subtract(start.toVector());
        return v.isZero() ? null : start.getWorld().rayTraceBlocks(start,v,v.length(),fluid,ignore);
    }
    public RayTraceResult rayTrace(Location p,Vector v,double distance,FluidCollisionMode fluid,double size,Predicate<Entity> entities,Predicate<Material> blocks) {
        return v.isZero() ? null : p.getWorld().rayTrace(p,v,distance,fluid,true,size,entities,blocks==null?null:b -> blocks.test(b.getType()));
    }
    public void playSoundAtLocation(AbstractLocation l,String sound,float volume,float pitch,double radius) {
        Location p=adapt(l);
        for (Player player : p.getWorld().getPlayers())
            if (radius<=0 || p.distanceSquared(player.getLocation())<=radius*radius) player.playSound(p,sound,volume,pitch);
    }

    public void sendBlockChange(Collection<AbstractPlayer> viewers,AbstractLocation l,AbstractBlock b) {
        Location pos=adapt(l);
        var packet=Packets.block(pos,MythicWire.state(b==null?pos.getBlock().getBlockData():b.getBlockData()));
        viewers.forEach(p -> Packets.send(adapt(p),packet));
    }
    public void sendMultiBlockChange(Collection<AbstractPlayer> viewers,Map<AbstractLocation,AbstractBlock> changes) {
        changes.forEach((l,b) -> sendBlockChange(viewers,l,b));
    }
    public void sendBlockDamaged(Collection<AbstractPlayer> viewers,AbstractLocation l,int stage) {
        byte[] packet=MythicWire.damage(adapt(l),stage);
        viewers.forEach(p -> Packets.send(adapt(p),packet));
    }
    public void applyPhysics(Block b) { b.setBlockData(b.getBlockData(),true); }
    public void togglePowerable(AbstractLocation l) { togglePowerable(l,0); }
    public void togglePowerable(AbstractLocation l,long duration) {
        Block block=adapt(l).getBlock();
        if (!(block.getBlockData() instanceof Powerable power)) return;
        var original=power.clone();
        power.setPowered(!power.isPowered());
        block.setBlockData(power);
        if (duration>0) Bukkit.getScheduler().runTaskLater(VolatileCodeHandler.getPlugin(),() -> {
            if (block.getBlockData().matches(power)) block.setBlockData(original);
        },duration);
    }
    public void togglePiston(AbstractLocation l) {
        Block block=adapt(l).getBlock();
        if (block.getBlockData() instanceof org.bukkit.block.data.type.Piston piston) {
            piston.setExtended(!piston.isExtended());
            block.setBlockData(piston);
        }
    }
    public boolean pushBlock(AbstractLocation l,AbstractDirection d) {
        Block source=adapt(l).getBlock(),dest=source.getRelative(BlockFace.valueOf(d.name()));
        if (!dest.isEmpty() || source.isEmpty() || source.getState() instanceof TileState) return false;
        dest.setBlockData(source.getBlockData(),false);
        source.setType(Material.AIR);
        return true;
    }
    public void throwBlock(AbstractLocation loc,Material m,AbstractVector v,int ticks,boolean hide) { launch(adapt(loc),m.createBlockData(),adapt(v),ticks,hide); }
    public void throwBlock(AbstractLocation loc,BlockState b,AbstractVector v,int ticks,boolean hide) { launch(adapt(loc),b.getBlockData(),adapt(v),ticks,hide); }
    private void launch(Location pos,BlockData data,Vector velocity,int ticks,boolean hide) {
        int id=Packets.nextId();
        var players=List.copyOf(pos.getWorld().getPlayers());
        var spawn=Packets.add(id,UUID.randomUUID(),EntityType.FALLING_BLOCK,pos,0,MythicWire.state(data),velocity);
        for (Player player : players) {
            if (hide) Packets.send(player,Packets.block(pos,0));
            Packets.send(player,spawn);
        }
        Bukkit.getScheduler().runTaskLater(VolatileCodeHandler.getPlugin(),() -> {
            for (Player p : players) if (p.isOnline() && p.getWorld()==pos.getWorld()) {
                Packets.send(p,Packets.remove(id));
                if (hide) Packets.send(p,Packets.block(pos,MythicWire.state(pos.getBlock().getBlockData())));
            }
        },Math.max(1,ticks));
    }
    public Entity spawnInvisibleArmorStand(Location pos) {
        var stand=pos.getWorld().spawn(pos,ArmorStand.class);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setMarker(true);
        return stand;
    }
    public PacketArmorStand.PacketArmorStandEntityRenderer createVirtualArmorStandRenderer(PacketArmorStand e) { return new Visual(e,EntityType.ARMOR_STAND); }
    public PacketFallingBlock.PacketFallingBlockEntityRenderer createVirtualBlockRenderer(PacketFallingBlock e) { return new Visual(e,EntityType.FALLING_BLOCK); }
    public PacketItem.PacketItemEntityRenderer createVirtualItemRenderer(PacketItem e) { return new Visual(e,EntityType.ITEM); }
    public PacketBlockDisplay.PacketBlockDisplayEntityRenderer createVirtualDisplayBlockEntityRenderer(PacketBlockDisplay e) { return new Visual(e,EntityType.BLOCK_DISPLAY); }
    public PacketItemDisplay.PacketItemDisplayEntityRenderer createVirtualDisplayItemEntityRenderer(PacketItemDisplay e) { return new Visual(e,EntityType.ITEM_DISPLAY); }
    public PacketTextDisplay.PacketTextDisplayEntityRenderer createVirtualTextDisplayEntityRenderer(PacketTextDisplay e) { return new Visual(e,EntityType.TEXT_DISPLAY); }

    private Set<String> variants(Keyed variant) {
        if (variant==null) return Set.of();
        var key=variant.getKey();
        return VolatileCompatibilityHandler.variantValues(key.getKey().toUpperCase(Locale.ROOT),key);
    }
    public Set<String> getWolfVariantValues(Wolf mob) { return variants(mob.getVariant()); }
    public Set<String> getChickenVariantValues(Chicken mob) { return variants(mob.getVariant()); }
    public Set<String> getCowVariantValues(Cow mob) { return variants(mob.getVariant()); }
    public Set<String> getPigVariantValues(Pig mob) { return variants(mob.getVariant()); }
    public void setCowVariant(Cow cow,String name) {
        var registry=Bukkit.getRegistry(Cow.Variant.class);
        var variant=registry==null ? null : registry.get(NamespacedKey.fromString(key(name)));
        if (variant!=null) cow.setVariant(variant);
    }
    public void setCubeMobSize(Entity e,int size) {
        if (e instanceof AbstractCubeMob cube) cube.setSize(Math.max(1,size));
    }
    public void setSulfurCubeArchetype(Entity e,String name) {
        Material m=Material.matchMaterial(name);
        if (e instanceof SulfurCube cube && m!=null && m.isBlock() && m.isItem()) cube.setEquipped(new org.bukkit.inventory.ItemStack(m));
    }
    private org.bukkit.block.banner.Pattern pattern(DyeColor color,String name) {
        var type=Registry.BANNER_PATTERN.get(NamespacedKey.fromString(key(name)));
        return type==null ? null : new org.bukkit.block.banner.Pattern(color,type);
    }
    public void setLegacyBannerPattern(Banner banner,DyeColor color,String name) {
        var pattern=pattern(color,name);
        if (pattern!=null) banner.addPattern(pattern);
    }
    public void setLegacyBannerPattern(org.bukkit.inventory.meta.BannerMeta meta,DyeColor color,String name) {
        var pattern=pattern(color,name);
        if (pattern!=null) meta.addPattern(pattern);
    }

    private record Category(String getName) implements MobSpawnCategory {}
    private record Population(AbstractWorld getWorld,int getSpawnableChunkCount,int getMaxMobsPerPlayer,
                              Map<MobSpawnCategory,Integer> getCurrentMobCounts) implements MythicSpawnState {
        public int getMaxMobCount() { return getMaxMobsPerPlayer*getSpawnableChunkCount/289; }
        public Collection<MobSpawnCategory> getCategories() { return getCurrentMobCounts.keySet(); }
        public int getCurrentMobCount(MobSpawnCategory c) { return getCurrentMobCounts.getOrDefault(new Category(c.getName()),0); }
        public int getMonsterCount() { return getCurrentMobCount(new Category("MONSTER")); }
    }
    public MythicSpawnState getSpawnState(AbstractWorld world) {
        World w=adapt(world);
        Map<MobSpawnCategory,Integer> counts=new LinkedHashMap<>();
        for (SpawnCategory c : SpawnCategory.values()) counts.put(new Category(c.name()),0);
        for (var e : w.getEntities()) if (e instanceof Mob) counts.merge(new Category(e.getType().getSpawnCategory().name()),1,Integer::sum);
        return new Population(world,w.getLoadedChunks().length,w.getSpawnLimit(SpawnCategory.MONSTER),counts);
    }
    public byte getSpawnRange(AbstractWorld w) { return (byte)Math.clamp(adapt(w).getViewDistance(),1,8); }
    public int getMobCountNear(AbstractEntity e) { return (int)adapt(e).getNearbyEntities(16,16,16).stream().filter(Mob.class::isInstance).count(); }
}
