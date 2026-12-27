package org.dynmap.bukkit.helper.v121_4;

import java.util.*;
import nativehost.Blocks;
import static nativehost.DynmapRegistry.BLOCKS;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.dynmap.DynmapChunk;
import org.dynmap.bukkit.helper.*;
import org.dynmap.renderer.DynmapBlockState;
import org.dynmap.utils.*;

public final class BukkitVersionHelperSpigot121_4 extends BukkitVersionHelper {
    private final List<Biome> biomes = Registry.BIOME.stream().toList();

    public String[] getBlockNames() { return BLOCKS.stream().map(d -> "minecraft:" + d.name).toArray(String[]::new); }
    public BukkitMaterial[] getMaterialList() {
        return BLOCKS.stream().map(d -> new BukkitMaterial(d.name,d.solid(),d.liquid())).toArray(BukkitMaterial[]::new);
    }
    public String getStateStringByCombinedId(int id,int meta) {
        String text = Blocks.text(id);
        int start = text.indexOf('[');
        return start < 0 ? "" : text.substring(start+1,text.length()-1);
    }
    public void initializeBlockStates() {
        stateByID = new DynmapBlockState[BLOCKS.stream().mapToInt(d -> d.first+d.count).max().orElseThrow()];
        for (var d : BLOCKS) {
            for (int i=0;i<d.count;i++) {
                int id = d.first+i;
                String props = getStateStringByCombinedId(id,0);
                var b = new DynmapBlockState.Builder().setBlockName("minecraft:"+d.name)
                    .setBaseState(stateByID[d.first]).setStateIndex(i).setStateName(props).setAttenuatesLight(d.opacity);
                if (d.solid()) b.setSolid();
                if (d.air()) b.setAir();
                if (d.name.endsWith("_log") || d.name.endsWith("_wood")) b.setLog();
                if (d.name.endsWith("_leaves")) b.setLeaves();
                if (props.contains("waterlogged=true") || Set.of("kelp","kelp_plant","seagrass","tall_seagrass","bubble_column").contains(d.name)) b.setWaterlogged();
                stateByID[id] = b.build();
            }
        }
    }

    public Object[] getBiomeBaseList() { return biomes.toArray(); }
    public int getBiomeBaseID(Object b) { return biomes.indexOf(b); }
    public String getBiomeBaseIDString(Object b) { return ((Biome)b).getKey().getKey(); }
    public String getBiomeBaseResourceLocsation(Object b) { return ((Biome)b).getKey().toString(); }
    public String[] getBiomeNames() { return biomes.stream().map(this::getBiomeBaseIDString).toArray(String[]::new); }
    private net.minecraft.world.level.biome.Biome climate(Object b) {
        return net.minecraft.world.level.biome.Biome.of((Biome)b).value();
    }
    public float getBiomeBaseTemperature(Object b) { return climate(b).getBaseTemperature(); }
    public float getBiomeBaseHumidity(Object b) { return climate(b).getDownfall(); }
    public int getBiomeBaseWaterMult(Object b) { return climate(b).getSpecialEffects().waterColor(); }
    public Object[] getBiomeBaseFromSnapshot(ChunkSnapshot s) {
        Biome[] result = new Biome[256];
        for (int i=0;i<256;i++) result[i] = s.getBiome(i&15,i>>4);
        return result;
    }

    public boolean useGenericCache() { return true; }
    public boolean isUnsafeAsync() { return false; }
    public MapChunkCache getChunkCache(BukkitWorld dw,List<DynmapChunk> chunks) {
        var cache = new MapChunkCache121_4(gencache);
        cache.setChunks(dw,chunks);
        return cache;
    }
    public int getWorldMinY(World w) { return w.getMinHeight(); }
    public Polygon getWorldBorder(World w) {
        var border = w.getWorldBorder();
        double half = border.getSize()/2;
        if (half >= 29999984) return null;
        var center = border.getCenter();
        Polygon p = new Polygon();
        for (int dx : new int[]{-1,1}) {
            p.addVertex(center.getX()+dx*half,center.getZ()-dx*half);
            p.addVertex(center.getX()+dx*half,center.getZ()+dx*half);
        }
        return p;
    }
    public long getInhabitedTicks(Chunk c) { return c.getInhabitedTime(); }
    public Object getUnloadQueue(World w) { return null; }
    public boolean isInUnloadQueue(Object q,int x,int z) { return false; }
    public void unloadChunkNoSave(World w,Chunk c,int x,int z) {}
    public Map<?,?> getTileEntitiesForChunk(Chunk c) {
        Map<Location,BlockState> tiles = new HashMap<>();
        for (var tile : c.getTileEntities()) tiles.put(tile.getLocation(),tile);
        return tiles;
    }
    public int getTileEntityX(Object t) { return ((BlockState)t).getX(); }
    public int getTileEntityY(Object t) { return ((BlockState)t).getY(); }
    public int getTileEntityZ(Object t) { return ((BlockState)t).getZ(); }
    public Object readTileEntityNBT(Object t,World w) {
        byte[] raw = (byte[])nativehost.Host.call("b.nbt",w.getName(),getTileEntityX(t),getTileEntityY(t),getTileEntityZ(t));
        if (raw==null) return Map.of();
        try { return nativehost.Nbt.decode(raw,false); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    public Object getFieldValue(Object nbt,String field) { return ((Map<?,?>)nbt).get(field); }
    public Player[] getOnlinePlayers() { return Bukkit.getOnlinePlayers().toArray(Player[]::new); }
    public double getHealth(Player p) { return p.getHealth(); }
    public String getSkinURL(Player p) {
        var profile=p.getPlayerProfile();
        var textures=profile.getTextures();
        if (textures!=null && textures.getSkin()!=null) return textures.getSkin().toExternalForm();
        for (var prop : profile.getProperties()) {
            if (!prop.getName().equals("textures")) continue;
            try {
                String json=new String(Base64.getDecoder().decode(prop.getValue()),java.nio.charset.StandardCharsets.UTF_8);
                var root=com.google.gson.JsonParser.parseString(json).getAsJsonObject();
                var skin=root.getAsJsonObject("textures").getAsJsonObject("SKIN");
                var uri=java.net.URI.create(skin.get("url").getAsString());
                if ("textures.minecraft.net".equalsIgnoreCase(uri.getHost()) && uri.getPath().matches("/texture/[a-fA-F0-9]+"))
                    return "https://textures.minecraft.net"+uri.getPath();
            } catch (IllegalArgumentException | IllegalStateException | NullPointerException | com.google.gson.JsonParseException ignored) {}
        }
        return null;
    }
    public void sendTitleText(Player p,String title,String subtitle,int in,int stay,int out) { p.sendTitle(title,subtitle,in,stay,out); }
}
