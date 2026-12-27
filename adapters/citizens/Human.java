package net.citizensnpcs.nms.v26_4_R1.util;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import io.papermc.paper.entity.TeleportFlag;
import java.util.*;
import java.util.function.Consumer;
import nativehost.Packets;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.npc.skin.*;
import net.citizensnpcs.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

final class Human extends PlayerMock implements SkinnableEntity, EntityPacketTracker, Sittable {
    private final NPC npc;
    private final GameProfile profile;
    private final int id = Packets.nextId(), seat = Packets.nextId();
    private final UUID seatId = UUID.randomUUID();
    @Override public org.bukkit.attribute.AttributeInstance getAttribute(org.bukkit.attribute.Attribute a) {
        var now = super.getAttribute(a);
        return now != null ? now : defaults.getAttribute(a);
    }
    private final org.bukkit.attribute.Attributable defaults = EntityType.PLAYER.getDefaultAttributes();
    final Set<Player> viewers = new HashSet<>();
    private SkinPacketTracker tracker;
    private int layers = 127, use, pose;
    private boolean removed, sitting, grounded;
    private double fallSpeed;
    private Location previous;
    private float oldHead;
    float head;
    private byte[] lastMeta, lastGear;
    private ItemStack[] worn;

    Human(NPC npc, Location at, String name) {
        super((ServerMock) Bukkit.getServer(), name, npc.getMinecraftUniqueId());
        this.npc = npc;
        profile = new GameProfile(getUniqueId(), name);
        setLocation(at);
        head = at.getYaw();
    }

    public NPC getNPC() { return npc; }
    public int getEntityId() { return id; }
    public boolean isValid() { return !removed; }
    public boolean isDead() { return removed; }
    public boolean teleport(Location at, TeleportCause cause, TeleportFlag... flags) {
        setLocation(at);
        head = at.getYaw();
        return true;
    }
    public void remove() { removed = true; unlinkAll(p -> {}); }
    public GameProfile gameProfile() { return profile; }
    public SkinPacketTracker getSkinTracker() {
        if (tracker == null) tracker = new SkinPacketTracker(this);
        return tracker;
    }
    public void setSkinFlags(byte flags) { layers = flags & 127; }
    public void applyTexture(SkinProperty skin) {
        var properties = profile.properties();
        var value = new Property(skin.name, skin.value, skin.signature);
        if (properties.containsEntry(skin.name, value)) return;
        properties.replaceValues(skin.name, List.of(value));
        getPlayerProfile().setProperty(new com.destroystokyo.paper.profile.ProfileProperty(
            skin.name, skin.value, skin.signature));
        unlinkAll(p -> {});
    }

    byte[] info() {
        var skins = profile.properties().values().stream()
            .map(v -> new Packets.Skin(v.name(), v.value(), v.signature())).toList();
        return Packets.info(0xbd, List.of(new Packets.Profile(getUniqueId(), profile.name(), skins,
            0, !npc.shouldRemoveFromTabList(), 0, null, 0, true)));
    }
    private Location below(Location at) { return at.clone().subtract(0, .35, 0); }
    private byte[] metadata() {
        int flags = (isSneaking() ? 2 : 0) | (isInvisible() ? 32 : 0) | (isGlowing() ? 64 : 0);
        return new Packets.Meta(id).bits(0, flags).optional(2, customName()).bool(3, isCustomNameVisible()).bool(5, true).pose(6, isSneaking() ? 5 : pose)
            .bits(8, use).bed(14, pose == 2 ? getLocation() : null).bits(16, layers).build();
    }
    private byte[] gear() {
        var i = getInventory();
        ItemStack[] current = {i.getItemInMainHand(), i.getItemInOffHand(), i.getBoots(), i.getLeggings(),
            i.getChestplate(), i.getHelmet()};
        if (lastGear != null && Arrays.equals(worn, current)) return lastGear;
        Map<Integer,ItemStack> items = new LinkedHashMap<>();
        for (int slot = 0; slot < current.length; slot++) {
            if (current[slot] != null) current[slot] = current[slot].clone();
            items.put(slot, current[slot]);
        }
        worn = current;
        return Packets.equipment(id, items);
    }
    private void addSeat(List<byte[]> out, Location at) {
        out.add(Packets.add(seat, seatId, EntityType.ARMOR_STAND, below(at), 0, 0, null));
        out.add(new Packets.Meta(seat).bits(0, 32).bool(5, true).bits(15, 16).build());
        out.add(Packets.passengers(seat, id));
    }
    public void link(Player p) {
        if (removed || !p.isOnline() || viewers.contains(p)) return;
        Location at = getLocation();
        List<byte[]> out = new ArrayList<>();
        out.add(info());
        out.add(Packets.add(id, getUniqueId(), EntityType.PLAYER, at, head, 0, null));
        out.add(metadata());
        out.add(lastGear == null ? gear() : lastGear);
        if (sitting) addSeat(out, at);
        Packets.bundle(p, out);
        viewers.add(p);
        if (npc.shouldRemoveFromTabList()) Bukkit.getScheduler().runTaskLater(
            net.citizensnpcs.api.CitizensAPI.getPlugin(), () -> {
                if (viewers.contains(p) && p.isOnline()) Packets.send(p, Packets.forget(List.of(getUniqueId())));
            }, 20);
    }
    public void unlink(Player p) {
        if (viewers.remove(p) && p.isOnline()) Packets.bundle(p, List.of(Packets.remove(id, seat), Packets.forget(List.of(getUniqueId()))));
    }
    public void unlinkAll(Consumer<Player> callback) {
        for (Player p : List.copyOf(viewers)) { unlink(p); callback.accept(p); }
    }

    public boolean isSitting() { return sitting; }
    public void setSitting(boolean value) {
        animate(value ? PlayerAnimation.SIT : PlayerAnimation.STOP_SITTING, viewers);
    }
    public boolean isOnGround() { return grounded; }

    private void gravity() {
        Location at = getLocation();
        if (sitting || !hasGravity() || npc.isFlyable() || npc.getNavigator().isNavigating()
                || at.getY() <= at.getWorld().getMinHeight()) {
            fallSpeed = 0;
            return;
        }
        double next = at.getY() + (fallSpeed - .08) * .98;
        grounded = false;
        for (int y = at.getBlockY(); y >= Math.floor(next) - 1 && y >= at.getWorld().getMinHeight(); y--) {
            var block = at.getWorld().getBlockAt(at.getBlockX(), y, at.getBlockZ());
            if (block.isEmpty()) continue;
            var bounds = NMSImpl.shape(block);
            if (bounds == null) continue;
            double top = y + bounds.getMaxY();
            if (top <= at.getY() + .001 && top >= next) {
                next = top;
                grounded = true;
                break;
            }
        }
        fallSpeed = grounded ? 0 : next - at.getY();
        if (at.getY() != next) {
            at.setY(next);
            setLocation(at);
        }
    }

    public void run() {
        if (removed) return;
        gravity();
        if (viewers.isEmpty() && Bukkit.getOnlinePlayers().isEmpty()) return;
        Location at = getLocation();
        List<byte[]> out = new ArrayList<>();
        if (!at.equals(previous) || head != oldHead) {
            out.add(Packets.sync(id, at, head, isOnGround()));
            out.add(Packets.head(id, head));
            if (sitting) out.add(Packets.sync(seat, below(at), 0, true));
            previous = at;
            oldHead = head;
        }
        byte[] meta = metadata(), equipment = gear();
        if (!Arrays.equals(meta, lastMeta)) out.add(meta);
        if (!Arrays.equals(equipment, lastGear)) out.add(equipment);
        lastMeta = meta;
        lastGear = equipment;
        viewers.removeIf(p -> !p.isOnline());
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld() != at.getWorld() || p.getLocation().distanceSquared(at) > 64*64 || npc.isHiddenFrom(p)) unlink(p);
            else if (!viewers.contains(p)) link(p);
            else if (!out.isEmpty()) Packets.bundle(p, out);
        }
    }

    void hit(Player source) {
        damage(1, source);
        animate(PlayerAnimation.HURT, viewers);
        if (!removed && getHealth() <= 0) npc.despawn(net.citizensnpcs.api.event.DespawnReason.DEATH);
    }

    void animate(PlayerAnimation anim, Iterable<Player> players) {
        List<byte[]> out = new ArrayList<>();
        switch (anim) {
            case ARM_SWING, ARM_SWING_OFFHAND -> out.add(Packets.swing(id, anim == PlayerAnimation.ARM_SWING_OFFHAND));
            case CRIT, MAGIC_CRIT -> out.add(Packets.animate(id, anim == PlayerAnimation.CRIT ? 1 : 2));
            case HURT -> out.add(Packets.event(id, 2));
            case SLEEP -> pose = 2;
            case START_ELYTRA -> pose = 1;
            case STOP_ELYTRA, STOP_SLEEPING, LEAVE_BED -> pose = 0;
            case SNEAK, STOP_SNEAKING -> setSneaking(anim == PlayerAnimation.SNEAK);
            case START_USE_MAINHAND_ITEM, EAT_FOOD -> use = 1;
            case START_USE_OFFHAND_ITEM -> use = 3;
            case STOP_USE_ITEM -> use = 0;
            case SIT, STOP_SITTING -> {
                if (sitting == (anim == PlayerAnimation.SIT)) return;
                sitting = !sitting;
                if (sitting) addSeat(out, getLocation()); else out.add(Packets.remove(seat));
                previous = null;
            }
        }
        if (!out.isEmpty()) for (Player p : players) if (viewers.contains(p)) Packets.bundle(p, out);
    }
}
