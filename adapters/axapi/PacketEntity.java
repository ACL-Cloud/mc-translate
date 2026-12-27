package ROOT.axapi.nms.v26_4.entity;

import ROOT.axapi.AxPlugin;
import ROOT.axapi.events.PacketEntityInteractEvent;
import ROOT.axapi.items.WrappedItemStack;
import ROOT.axapi.packetentity.meta.*;
import ROOT.axapi.packetentity.meta.entity.*;
import ROOT.axapi.packetentity.tracker.EntityTracker;
import ROOT.axapi.utils.EquipmentSlot;
import ROOT.axapi.utils.Quaternion;
import ROOT.axapi.utils.Vector3f;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import nativehost.Blocks;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.EulerAngle;

public final class PacketEntity implements ROOT.axapi.packetentity.PacketEntity {
    // EntityTracker installs this field by name.
    private volatile EntityTracker.TrackedEntity tracker;
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    private final EntityType type;
    private final Metadata fields = new Metadata();
    private final EntityMeta meta;
    private final Map<EquipmentSlot,WrappedItemStack> gear = new EnumMap<>(EquipmentSlot.class);
    private final Map<UUID,Boolean> visibility = new ConcurrentHashMap<>();
    private volatile boolean visible = true;
    private volatile int range = 4096, vehicle = -1;
    private volatile Location at;
    private Consumer<PacketEntityInteractEvent> callback;

    public PacketEntity(EntityType type, Location at) {
        this.type = type;
        this.at = at.clone();
        meta = switch (type) {
            case ARMOR_STAND -> new ArmorStandMeta(fields);
            case TEXT_DISPLAY -> new TextDisplayMeta(fields);
            case ITEM_DISPLAY -> new ItemDisplayMeta(fields);
            case BLOCK_DISPLAY -> new BlockDisplayMeta(fields);
            case ITEM -> new ItemEntityMeta(fields);
            default -> new EntityMeta(fields);
        };
    }

    private byte[] metadata(List<Metadata.DataItem<?>> values) {
        var m = new Packets.Meta(id);
        if (values != null) for (var field : values) {
            int i = field.id();
            switch (field.getValue()) {
                case Byte x -> m.bits(i,x);
                case Integer x -> m.integer(i,x);
                case Float x -> m.decimal(i,x);
                case Boolean x -> m.bool(i,x);
                case Component x -> m.component(i,x);
                case Optional<?> x -> m.optional(i,(Component)x.orElse(null));
                case Vector3f x -> m.vector(i,x.x(),x.y(),x.z());
                case Quaternion x -> m.quaternion(i,x.x(),x.y(),x.z(),x.w());
                case EulerAngle x -> m.rotations(i,(float)x.getX(),(float)x.getY(),(float)x.getZ());
                case WrappedItemStack x -> m.item(i,x.toBukkit());
                case BlockData x -> m.block(i,Blocks.id(x.getAsString()));
                case Pose x -> m.pose(i,x.ordinal());
                case null, default -> {}
            }
        }
        return m.build();
    }
    private void broadcast(byte[] packet) {
        var t = tracker;
        if (t != null) t.broadcast(packet);
    }
    private byte[] equipment() {
        Map<Integer,ItemStack> items = new TreeMap<>();
        gear.forEach((slot,value) -> items.put(slot.ordinal(),value == null ? null : value.toBukkit()));
        return Packets.equipment(id,items);
    }
    public synchronized void addPairing(Player p) {
        List<byte[]> batch = new ArrayList<>();
        batch.add(Packets.add(id,uuid,type,at,at.getYaw(),0,null));
        batch.add(metadata(fields.getNonDefaultValues()));
        if (!gear.isEmpty()) batch.add(equipment());
        if (vehicle >= 0) batch.add(Packets.passengers(vehicle,id));
        Packets.bundle(p,batch);
    }
    public void removePairing(Player p) { Packets.send(p,Packets.remove(id)); }
    public void teleport(Location l) { at = l.clone(); broadcast(Packets.teleport(id,at,null,0,false)); }
    public UUID getUUID() { return uuid; }
    public Location location() { return at; }
    public EntityMeta meta() { return meta; }
    public int id() { return id; }
    public int viewDistanceSquared() { return range; }
    public void viewDistance(int n) { range = n*n; }
    private EntityTracker owner() { return AxPlugin.getPlugin(AxPlugin.class).tracker; }
    public void spawn() { if (tracker == null) owner().addEntity(this); }
    public void remove() { if (tracker != null) owner().removeEntity(this); }
    public void hide(Player p) { visibility.put(p.getUniqueId(),false); }
    public void show(Player p) { visibility.put(p.getUniqueId(),true); }
    public boolean canSee(Player p) { return visibility.getOrDefault(p.getUniqueId(),visible); }
    public void setVisibleByDefault(boolean value) { visible = value; }
    public synchronized void setItem(EquipmentSlot slot,WrappedItemStack item) {
        gear.put(slot,item);
        if (tracker != null) broadcast(equipment());
    }
    public synchronized WrappedItemStack getItem(EquipmentSlot slot) { return gear.get(slot); }
    public synchronized void sendChanges() {
        var changes = fields.packDirty();
        if (changes != null) broadcast(metadata(changes));
    }
    public void onInteract(Consumer<PacketEntityInteractEvent> action) { callback = action; }
    public void callInteract(PacketEntityInteractEvent event) {
        var t = tracker;
        Player player = event.getPlayer();
        if (callback==null || t==null || !t.seenBy.contains(player) || !canSee(player)) return;
        Location eye = player.getEyeLocation();
        if (eye.getWorld()==at.getWorld() && eye.distanceSquared(at)<=36) callback.accept(event);
    }
    public void ride(int target) { vehicle = target; broadcast(Packets.passengers(target,id)); }
    public void unRide(int target) { vehicle = -1; broadcast(Packets.passengers(target)); }
    public int riddenEntity() { return vehicle; }
    public void rotate(float yaw,float pitch) {
        at.setYaw(yaw); at.setPitch(pitch);
        broadcast(Packets.rotate(id,yaw,pitch,false));
    }
    public void rotateHead(float yaw) { broadcast(Packets.head(id,yaw)); }
    public void update() { broadcast(metadata(fields.getAll())); }
}
