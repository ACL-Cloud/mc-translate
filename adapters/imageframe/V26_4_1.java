package com.loohp.imageframe.nms;

import com.loohp.imageframe.libs.net.kyori.adventure.key.Key;
import com.loohp.imageframe.objectholders.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.Packets;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;
import org.bukkit.persistence.PersistentDataType;
import org.mockbukkit.mockbukkit.map.MapCanvasMock;
import org.mockbukkit.mockbukkit.map.MapViewMock;

public final class V26_4_1 extends NMSWrapper implements Listener {
    private static final NamespacedKey INVISIBLE = key("invisible_frame");
    private boolean listening;
    private synchronized void listen() {
        if (listening) return;
        var plugin = Bukkit.getPluginManager().getPlugin("ImageFrame");
        if (plugin != null && plugin.isEnabled()) {
            Bukkit.getPluginManager().registerEvents(this,plugin);
            listening = true;
        }
    }
    @EventHandler(ignoreCancelled=true)
    public void place(HangingPlaceEvent event) {
        if (event.getEntity() instanceof ItemFrame frame && event.getItemStack() != null && event.getItemStack().hasItemMeta() &&
            event.getItemStack().getItemMeta().getPersistentDataContainer().has(INVISIBLE,PersistentDataType.BYTE))
            frame.setVisible(false);
    }
    private static final List<String> ICONS = List.of("player frame red_marker blue_marker target_x target_point player_off_map player_off_limits mansion monument banner_white banner_orange banner_magenta banner_light_blue banner_yellow banner_lime banner_pink banner_gray banner_light_gray banner_cyan banner_purple banner_blue banner_brown banner_green banner_red banner_black red_x village_desert village_plains village_savanna village_snowy village_taiga jungle_temple swamp_hut trial_chambers abandoned_camp ancient_city desert_pyramid mineshaft ocean_ruin_warm".split(" "));
    private final Map<Integer,MapView> maps = new ConcurrentHashMap<>();
    private final Map<Integer,byte[]> pixels = new ConcurrentHashMap<>();
    private final Map<Integer,Set<UUID>> viewers = new ConcurrentHashMap<>();
    private static final NamespacedKey COMBINED = key("combined"), PLACEMENT = key("placement"), YAW = key("yaw"),
        IMAGE = key("image"), PART = key("part");
    private static NamespacedKey key(String value) { return new NamespacedKey("imageframe",value); }

    public void setColors(MapView map,byte[] colors) {
        if (colors == null || colors.length == 0) pixels.remove(map.getId());
        else if (colors.length == COLOR_ARRAY_LENGTH) pixels.put(map.getId(),colors.clone());
        else throw new IllegalArgumentException("Expected 128x128 pixels");
    }
    public Collection<Player> getViewers(MapView map) {
        Set<Player> result = new HashSet<>();
        var known = viewers.get(map.getId());
        if (known != null) known.removeIf(id -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) return true;
            result.add(p);
            return false;
        });
        for (Player p : Bukkit.getOnlinePlayers()) {
            var inv = p.getInventory();
            for (var item : List.of(inv.getItemInMainHand(),inv.getItemInOffHand()))
                if (item.getType() == Material.FILLED_MAP && item.getItemMeta() instanceof MapMeta meta &&
                    meta.hasMapId() && meta.getMapId() == map.getId()) result.add(p);
        }
        return result;
    }
    public boolean hasViewers(MapView map) { return !getViewers(map).isEmpty(); }
    public Integer toNMSMapIconType(MapCursor.Type type) {
        int i = ICONS.indexOf(type.getKey().getKey());
        return i < 0 ? 0 : i;
    }
    public Packets.Icon toNMSMapIcon(MapCursor cursor) {
        return new Packets.Icon(toNMSMapIconType(cursor.getType()),cursor.getX(),cursor.getY(),cursor.getDirection(),cursor.caption());
    }
    public boolean isRenderOnFrame(MapCursor.Type type) {
        return switch (toNMSMapIconType(type)) { case 0,2,3,6,7 -> false; default -> true; };
    }
    public synchronized int getNextAvailableMapId(World world) {
        MapView map;
        do { map = Bukkit.createMap(world); } while (maps.containsKey(map.getId()));
        maps.put(map.getId(),map);
        return map.getId();
    }
    public MapView getMapOrCreateMissing(World world,int id) {
        return maps.computeIfAbsent(id,k -> {
            MapView current = Bukkit.getMap(k);
            return current == null ? new MapViewMock(world,k) : current;
        });
    }
    private static final class Canvas extends MapCanvasMock {
        Canvas(MapViewMock view) { super(view); }
    }
    public MutablePair<byte[],List<MapCursor>> bukkitRenderMap(MapView view,Player player) {
        int id = view.getId();
        viewers.computeIfAbsent(id,k -> ConcurrentHashMap.newKeySet()).add(player.getUniqueId());
        byte[] base = pixels.get(id);
        byte[] colors = base == null ? new byte[COLOR_ARRAY_LENGTH] : base.clone();
        List<MapCursor> cursors = new ArrayList<>();
        for (MapRenderer renderer : view.getRenderers()) {
            Canvas canvas = new Canvas((MapViewMock)view);
            byte[][] below = new byte[128][128];
            for (int i=0;i<colors.length;i++) below[i%128][i/128] = colors[i];
            canvas.setBase(below);
            renderer.render(view,canvas,player);
            for (int i=0;i<colors.length;i++) {
                byte pixel = canvas.getPixel(i%128,i/128);
                if (pixel != -1) colors[i] = pixel;
            }
            for (int i=0;i<canvas.getCursors().size();i++) cursors.add(canvas.getCursors().getCursor(i));
        }
        return new MutablePair<>(colors,cursors);
    }
    public Set<Player> getEntityTrackers(Entity e) {
        var result = new HashSet<Player>();
        Location at = e.getLocation();
        for (var p : e.getWorld().getPlayers())
            if (p.canSee(e) && p.getLocation().distanceSquared(at) <= 128*128) result.add(p);
        return result;
    }
    public Object createMapPacket(int id,byte[] colors,Collection<MapCursor> cursors) {
        var icons = cursors == null ? null : cursors.stream().filter(MapCursor::isVisible).map(this::toNMSMapIcon).toList();
        return Packets.map(id,0,true,icons,0,0,128,128,colors == null || colors.length == 0 ? null : colors);
    }
    public Object createItemFrameItemChangePacket(int id,ItemStack item) { return new Packets.Meta(id).item(9,item).build(); }
    public Object createEntityFlagsPacket(Entity e,Boolean invisible,Boolean glowing) {
        boolean hidden = invisible != null ? invisible : e instanceof ItemFrame frame && !frame.isVisible();
        boolean glow = glowing != null ? glowing : e.isGlowing();
        return new Packets.Meta(e.getEntityId()).bits(0,(e.getFireTicks()>0?1:0) | (hidden?32:0) | (glow?64:0)).build();
    }
    public void sendPacket(Player p,Object packet) { Packets.send(p,(byte[])packet); }
    public CombinedMapItemInfo getCombinedMapItemInfo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        var tags = item.getItemMeta().getPersistentDataContainer();
        Integer index = tags.get(COMBINED,PersistentDataType.INTEGER);
        if (index == null) return null;
        String id = tags.get(PLACEMENT,PersistentDataType.STRING);
        Float yaw = tags.get(YAW,PersistentDataType.FLOAT);
        return id == null || yaw == null ? new CombinedMapItemInfo(index) :
            new CombinedMapItemInfo(index,new CombinedMapItemInfo.PlacementInfo(yaw,UUID.fromString(id)));
    }
    public ItemStack withCombinedMapItemInfo(ItemStack item,CombinedMapItemInfo info) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            var tags = meta.getPersistentDataContainer();
            tags.remove(COMBINED); tags.remove(PLACEMENT); tags.remove(YAW);
            if (info == null) return;
            tags.set(COMBINED,PersistentDataType.INTEGER,info.getImageMapIndex());
            if (info.hasPlacement()) {
                tags.set(PLACEMENT,PersistentDataType.STRING,info.getPlacement().getUniqueId().toString());
                tags.set(YAW,PersistentDataType.FLOAT,info.getPlacement().getYaw());
            }
        });
        return copy;
    }
    public FilledMapItemInfo getFilledMapItemInfo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        var tags = item.getItemMeta().getPersistentDataContainer();
        Integer index = tags.get(IMAGE,PersistentDataType.INTEGER), part = tags.get(PART,PersistentDataType.INTEGER);
        return index == null || part == null ? null : new FilledMapItemInfo(index,part);
    }
    public ItemStack withFilledMapItemInfo(ItemStack item,FilledMapItemInfo info) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            var tags = meta.getPersistentDataContainer();
            if (info == null) { tags.remove(IMAGE); tags.remove(PART); return; }
            tags.set(IMAGE,PersistentDataType.INTEGER,info.getImageMapIndex());
            tags.set(PART,PersistentDataType.INTEGER,info.getMapPartIndex());
        });
        return copy;
    }
    public ItemStack withInvisibleItemFrameMeta(ItemStack item) {
        if (item == null || item.isEmpty()) return item;
        listen();
        ItemStack copy = item.clone();
        copy.editMeta(meta -> meta.getPersistentDataContainer().set(INVISIBLE,PersistentDataType.BYTE,(byte)1));
        return copy;
    }
    public List<ItemStack> giveItems(Player p,List<ItemStack> items) {
        return new ArrayList<>(p.getInventory().addItem(items.toArray(ItemStack[]::new)).values());
    }
    public Key getWorldNamespacedKey(World world) { return Key.key(world.getKey().toString()); }
}
