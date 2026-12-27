package de.oliver.fancynpcs.v26_4;

import com.fancyinnovations.fancynpcs.libs.chatcolorhandler.paper.PaperColor;
import de.oliver.fancynpcs.api.*;
import de.oliver.fancynpcs.api.actions.ActionTrigger;
import de.oliver.fancynpcs.api.events.NpcSpawnEvent;
import de.oliver.fancynpcs.api.events.NpcPreInteractEvent;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;

public final class Npc_26_4 extends Npc {
    private static final List<NamedTextColor> COLORS = List.of(NamedTextColor.BLACK,NamedTextColor.DARK_BLUE,
        NamedTextColor.DARK_GREEN,NamedTextColor.DARK_AQUA,NamedTextColor.DARK_RED,NamedTextColor.DARK_PURPLE,
        NamedTextColor.GOLD,NamedTextColor.GRAY,NamedTextColor.DARK_GRAY,NamedTextColor.BLUE,NamedTextColor.GREEN,
        NamedTextColor.AQUA,NamedTextColor.RED,NamedTextColor.LIGHT_PURPLE,NamedTextColor.YELLOW,NamedTextColor.WHITE);
    private final int id = Packets.nextId();
    private final int seat = Packets.nextId();
    private final UUID uuid = UUID.randomUUID(), seatUuid = UUID.randomUUID();
    private final String local = generateLocalName();
    private final Map<String,String> attributes = new ConcurrentHashMap<>();
    private final Set<UUID> seated = ConcurrentHashMap.newKeySet();
    private final Map<UUID,EntityType> shown = new ConcurrentHashMap<>();

    public Npc_26_4(NpcData data) { super(data); }
    @Override public void create() {
        attributes.clear();
        if (!player()) isTeamCreated.clear();
        data.applyAllAttributes(this);
    }
    public void setAttribute(String name, String value) {
        if (value == null) attributes.remove(name);
        else attributes.put(name,name.equals("text") ? value : value.toLowerCase(Locale.ROOT));
    }
    private boolean enabled(String name) { return Boolean.parseBoolean(attributes.get(name)); }
    private boolean player() { return data.getType() == EntityType.PLAYER; }
    private boolean sitting() { return player() && "sitting".equals(attributes.get("pose")); }

    private List<Packets.Skin> skin(Player viewer) {
        if (data.isMirrorSkin()) return viewer.getPlayerProfile().getProperties().stream()
            .filter(s -> s.getName().equals("textures"))
            .map(s -> new Packets.Skin(s.getName(),s.getValue(),s.getSignature())).toList();
        var skin = data.getSkinData();
        return skin != null && skin.hasTexture()
            ? List.of(new Packets.Skin("textures",skin.getTextureValue(),skin.getTextureSignature())) : List.of();
    }
    private Component name(Player viewer) {
        String name = data.getDisplayName();
        return name == null || name.equalsIgnoreCase("<empty>") || name.isEmpty() ? null :
            (Component)PaperColor.handler().translate(name,viewer);
    }
    private byte[] metadata(Player viewer, Component label) {
        int flags = (enabled("on_fire") ? 1 : 0) | (enabled("invisible") ? 32 : 0) | (data.isGlowing() ? 64 : 0);
        int pose = switch (player() ? attributes.getOrDefault("pose","standing") : "standing") {
            case "sleeping" -> 2;
            case "swimming" -> 3;
            case "crouching" -> 5;
            default -> 0;
        };
        var m = new Packets.Meta(id).bits(0,flags | (pose == 5 ? 2 : 0)).bool(4,enabled("silent"))
            .bool(5,true).pose(6,pose).integer(7,enabled("shaking") ? 140 : 0);
        if (player()) m.decimal(9,20).bits(16,127).bed(14,pose == 2 ? data.getLocation() : null);
        else {
            m.optional(2,label).bool(3,label != null);
            if (data.getType() == EntityType.MANNEQUIN)
                m.bits(16,127).profile(17,uuid,local,skin(viewer),null,null,null,null).bool(18,true);
        }
        Class<?> type = data.getType().getEntityClass();
        if (type != null && LivingEntity.class.isAssignableFrom(type)) {
            m.bits(8,switch (attributes.getOrDefault("use_item","none")) {
                case "main_hand" -> 1;
                case "off_hand" -> 3;
                default -> 0;
            });
            if (Ageable.class.isAssignableFrom(type) && attributes.containsKey("baby"))
                m.bool(data.getType() == EntityType.PIGLIN ? 17 : 16,enabled("baby"));
            if (type == ArmorStand.class) m.bits(15,enabled("show_arms") ? 4 : 0);
        }
        MobData.write(m,data.getType(),attributes,viewer);
        return m.build();
    }
    private static void listen(Player viewer) {
        var plugin = FancyNpcsPlugin.get();
        Packets.clicks(viewer,"fancynpcs",(target,left) -> {
            if (target < Integer.MAX_VALUE/2) return;
            Bukkit.getScheduler().runTask(plugin.getPlugin(),() -> {
                Npc npc = plugin.getNpcManager().getNpc(target);
                if (npc == null || !viewer.isOnline() || !npc.isShownFor(viewer)) return;
                Location at = npc.getData().getLocation();
                if (at != null && viewer.getWorld() == at.getWorld() && viewer.getLocation().distanceSquared(at) <= 64) {
                    var trigger = left ? ActionTrigger.LEFT_CLICK : ActionTrigger.RIGHT_CLICK;
                    if (new NpcPreInteractEvent(npc,viewer,trigger).callEvent()) npc.interact(viewer,trigger);
                }
            });
        });
    }
    @Override public void spawn(Player viewer) {
        if (Bukkit.isPrimaryThread()) fancyNpcsPlugin.getNpcThread().execute(() -> spawnAsync(viewer));
        else spawnAsync(viewer);
    }
    private void spawnAsync(Player viewer) {
        Location at = data.getLocation();
        if (at == null || !viewer.isOnline() || at.getWorld() != viewer.getWorld() || !data.isSpawnEntity()) return;
        if (!new NpcSpawnEvent(this,viewer).callEvent()) return;
        if (Packets.channel(viewer).pipeline().get("fancynpcs") == null) listen(viewer);
        render(viewer,true,false);
    }
    private Packets.Profile profile(Player viewer, Component label) {
        return new Packets.Profile(uuid,local,skin(viewer),0,data.isShowInTab(),0,label,-1,true);
    }
    private synchronized void render(Player viewer, boolean spawn, boolean swing) {
        attributes.clear();
        data.getAttributes().forEach((a,value) -> setAttribute(a.getName(),value));
        UUID v = viewer.getUniqueId();
        Component label = name(viewer);
        Location at = data.getLocation();
        // What the player list is told: the name shown, and that the entry is listed when it has to stay.
        int told = 0x20 | (data.isShowInTab() ? 8 : 0);
        if (spawn) {
            var list = new ArrayList<byte[]>();
            if (shown.containsKey(v)) hide(v,list);
            if (player()) list.add(Packets.info(told | 1,List.of(profile(viewer,null))));
            list.add(Packets.add(id,uuid,data.getType(),at,at.getYaw(),0,null));
            shown.put(v,data.getType());
            isVisibleForPlayer.put(v,true);
            int delay = fancyNpcsPlugin.getFancyNpcConfig().getRemoveNpcsFromPlayerlistDelay();
            if (!data.isShowInTab() && delay > 0) fancyNpcsPlugin.getNpcThread().schedule(
                () -> Packets.send(viewer,Packets.forget(List.of(uuid))),delay,java.util.concurrent.TimeUnit.MILLISECONDS);
            Packets.bundle(viewer,list);
        }
        var list = new ArrayList<byte[]>();
        if (player()) list.add(Packets.info(told,List.of(profile(viewer,label))));
        int color = data.getGlowingColor() == null ? -1 : COLORS.indexOf(data.getGlowingColor());
        String name = "npc-" + local;
        var team = new Packets.Team(Component.text(name),player() ? label : null,null,label == null ? 1 : 0,
            data.isCollidable() ? 0 : 1,color,0);
        boolean known = isTeamCreated.getOrDefault(v,false);
        list.add(Packets.team(name,known ? 2 : 0,team,List.of(player() ? local : uuid.toString())));
        isTeamCreated.put(v,true);
        list.add(metadata(viewer,label));
        if (player() || data.getType().isAlive()) {
            Map<Integer,ItemStack> slots = new LinkedHashMap<>();
            if (data.getEquipment() != null) data.getEquipment().forEach((slot,item) -> slots.put(slot.ordinal(),item));
            if (!slots.isEmpty()) list.add(Packets.equipment(id,slots));
            list.add(Packets.attributes(id,Map.of(30,(double)data.getScale())));
        }
        if (sitting() && seated.add(v)) {
            Location support = support();
            list.add(Packets.add(seat,seatUuid,EntityType.ARMOR_STAND,support,0,0,null));
            list.add(new Packets.Meta(seat).bits(0,32).bool(5,true).bits(15,16).build());
            list.add(Packets.passengers(seat,id));
        } else if (!sitting() && seated.remove(v)) list.add(Packets.remove(seat));
        position(list,swing);
        Packets.bundle(viewer,list);
    }
    private Location support() { return data.getLocation().clone().subtract(0,0.3,0); }
    private void hide(UUID viewer, List<byte[]> list) {
        if (shown.remove(viewer) == EntityType.PLAYER) list.add(Packets.forget(List.of(uuid)));
        list.add(Packets.remove(id));
        if (seated.remove(viewer)) list.add(Packets.remove(seat));
        isVisibleForPlayer.put(viewer,false);
    }
    @Override public synchronized void remove(Player viewer) {
        if (!shown.containsKey(viewer.getUniqueId())) return;
        var list = new ArrayList<byte[]>();
        hide(viewer.getUniqueId(),list);
        Packets.bundle(viewer,list);
    }
    @Override public void update(Player viewer, boolean swing) {
        if (isShownFor(viewer)) render(viewer,false,swing);
    }
    private void position(List<byte[]> list, boolean swing) {
        Location at = data.getLocation();
        if (sitting()) list.add(Packets.sync(seat,support(),0,true));
        list.add(Packets.sync(id,at,at.getYaw(),enabled("on_ground")));
        if (swing) list.add(Packets.swing(id,false));
    }
    @Override public void move(Player viewer, boolean swing) {
        if (!isShownFor(viewer)) return;
        var list = new ArrayList<byte[]>();
        position(list,swing);
        Packets.bundle(viewer,list);
    }
    @Override public void lookAt(Player viewer, Location target) {
        if (!isShownFor(viewer)) return;
        Location from = data.getLocation().clone().add(0,getEyeHeight(),0);
        var delta = target.toVector().subtract(from.toVector());
        if (delta.lengthSquared() == 0) return;
        from.setDirection(delta);
        Packets.bundle(viewer,List.of(Packets.rotate(id,from.getYaw(),from.getPitch(),enabled("on_ground")),Packets.head(id,from.getYaw())));
    }
    @Override protected void refreshEntityData(Player viewer) {
        if (isShownFor(viewer)) Packets.send(viewer,metadata(viewer,name(viewer)));
    }
    public void setSitting(ServerPlayer viewer) {
        var pose = fancyNpcsPlugin.getAttributeManager().getAttributeByName(EntityType.PLAYER,"pose");
        if (pose != null) data.addAttribute(pose,"sitting");
        update((Player)viewer.getBukkitEntity(),false);
    }
    @Override public int getEntityId() { return id; }
    @Override public float getEyeHeight() { return data.getScale() * (sitting() ? 1.25f : enabled("baby") ? .81f : 1.62f); }
    @Override public <T> T getNmsEntity_DO_NOT_USE() { return null; }
}
