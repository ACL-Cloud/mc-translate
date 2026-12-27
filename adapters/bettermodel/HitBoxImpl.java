package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.data.blueprint.ModelBoundingBox;
import kr.toxicity.model.api.entity.BaseEntity;
import kr.toxicity.model.api.event.ModelDamageSource;
import kr.toxicity.model.api.event.hitbox.*;
import kr.toxicity.model.api.mount.MountController;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import kr.toxicity.model.api.scheduler.ModelTask;
import nativehost.Packets;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.joml.Vector3f;

public final class HitBoxImpl implements HitBox {
    static final Map<Integer,HitBoxImpl> ACTIVE = new ConcurrentHashMap<>();
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    /** Carries the hit box: its moves are smooth for the player, those of an interaction entity are not. */
    private final int carrier = Packets.nextId();
    private final UUID carrierUuid = UUID.randomUUID();
    private final BaseEntity base;
    private final RenderedBone bone;
    private final ModelBoundingBox box;
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();
    private final Map<UUID,Player> viewers = new ConcurrentHashMap<>();
    private final Map<UUID,PlatformEntity> riders = new LinkedHashMap<>();
    private MountController controller;
    private HitBoxListener listener;
    private ModelTask task;
    private Location at;
    private float width,height;
    private boolean removing;

    HitBoxImpl(BaseEntity base,RenderedBone bone,ModelBoundingBox box,MountController mount,HitBoxListener listener) {
        this.base=base; this.bone=bone; this.box=box; controller=mount;
        listener(listener);
        at=position();
        ACTIVE.put(id,this);
        this.listener.handle(new HitBoxCreateEvent(this));
        task=source().taskLater(1,this::tick);
    }
    public int id() { return id; }
    public UUID uuid() { return uuid; }
    public RenderedBone positionSource() { return bone; }
    public PlatformEntity source() { return base.platform(); }
    public MountController mountController() { return controller; }
    public void mountController(MountController value) { controller=value; }
    public HitBoxListener listener() { return listener; }
    public void listener(HitBoxListener value) { listener=value==null ? HitBoxListener.EMPTY : value; }
    public boolean onWalk() { return base.onWalk(); }
    public Vector3f relativePosition() { return new Vector3f(bone.hitBoxPosition()); }
    private Location position() {
        var offset = relativePosition();
        var l = ((BukkitLocation)base.location()).source().clone();
        l.setYaw(0); l.setPitch(0);
        return l.add(offset.x,offset.y-box.y()*.5,offset.z);
    }
    private byte[] dimensions() {
        return new Packets.Meta(id).decimal(8,width).decimal(9,height).bool(10,true).build();
    }
    private void tick() {
        if (removing) return;
        if (base.dead()) { removeHitBox(); return; }
        listener.sync(this);
        if (removing) return;
        var next = position();
        boolean moved = !next.equals(at);
        at = next;
        float w = (float)Math.max(.01,Math.max(box.x(),box.z())*base.scale());
        float h = (float)Math.max(.01,box.y()*base.scale());
        boolean resized = width!=w || height!=h;
        width=w; height=h;
        Set<UUID> visible = new HashSet<>();
        var registry = registry().orElse(null);
        base.trackedBy().filter(v -> !hidden.contains(v.uuid()) && (registry==null || registry.isSpawned(v.uuid()))).forEach(v -> {
            Player p = ((BukkitPlayer)v).source();
            visible.add(v.uuid());
            if (viewers.put(v.uuid(),p)!=p) {
                var spawn = new ArrayList<byte[]>();
                spawn.add(Packets.add(carrier,carrierUuid,EntityType.ITEM_DISPLAY,at,0,0,null));
                spawn.add(new Packets.Meta(carrier).integer(10,3).build());
                spawn.add(Packets.add(id,uuid,EntityType.INTERACTION,at,0,0,null));
                spawn.add(dimensions());
                spawn.add(Packets.passengers(carrier,id));
                if (!riders.isEmpty()) spawn.add(passengers());
                Packets.bundle(p,spawn);
            } else {
                if (moved) Packets.send(p,Packets.teleport(carrier,at,null,0,false));
                if (resized) Packets.send(p,dimensions());
            }
        });
        for (var key : viewers.keySet()) if (!visible.contains(key)) forget(key);
        task=source().taskLater(1,this::tick);
    }
    private void forget(UUID key) {
        Player p = viewers.remove(key);
        if (p!=null) Packets.send(p,Packets.remove(id,carrier));
    }
    public void hide(PlatformPlayer player) { hidden.add(player.uuid()); forget(player.uuid()); }
    public void show(PlatformPlayer player) { hidden.remove(player.uuid()); }
    private byte[] passengers() {
        return Packets.passengers(id,riders.values().stream().mapToInt(e -> ((BukkitEntity)e).source().getEntityId()).toArray());
    }
    private void syncRiders() {
        byte[] packet = passengers();
        viewers.values().forEach(p -> Packets.send(p,packet));
    }
    public boolean hasMountDriver() { return !riders.isEmpty(); }
    public void mount(PlatformEntity rider) {
        if (removing || !controller.canMount() || riders.putIfAbsent(rider.uuid(),rider)!=null) return;
        listener.handle(new HitBoxMountEvent(this,rider));
        syncRiders();
    }
    public void dismount(PlatformEntity rider) {
        if (riders.remove(rider.uuid())!=null) {
            listener.handle(new HitBoxDismountEvent(this,rider));
            syncRiders();
        }
    }
    public void dismountAll() { List.copyOf(riders.values()).forEach(this::dismount); }
    public boolean forceDismount() { return removing; }
    public void removeHitBox() {
        if (removing) return;
        removing=true;
        ACTIVE.remove(id);
        if (task!=null) task.cancel();
        dismountAll();
        viewers.keySet().forEach(this::forget);
        listener.handle(new HitBoxRemoveEvent(this));
    }
    void interact(PlatformPlayer who,boolean attack) {
        Player p = viewers.get(who.uuid());
        if (p==null || removing || p.getWorld()!=at.getWorld() || p.getGameMode()==GameMode.SPECTATOR) return;
        var eye = p.getEyeLocation();
        var bounds = org.bukkit.util.BoundingBox.of(at, width*.5,0,width*.5).expand(0,0,0,0,height,0);
        var range = p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        var ray = bounds.rayTrace(eye.toVector(),eye.getDirection(),range==null ? 3 : range.getValue());
        if (ray==null) return;
        if (!attack) {
            var pos = ray.getHitPosition().subtract(at.toVector());
            listener.handle(new HitBoxInteractAtEvent(who,this,ModelInteractionHand.RIGHT,
                new Vector3f((float)pos.getX(),(float)pos.getY(),(float)pos.getZ())));
            return;
        }
        var target = ((BukkitEntity)source()).source();
        if (target==p || !p.hasLineOfSight(target) || target instanceof Player && !p.getWorld().getPVP()) return;
        var attackDamage = p.getAttribute(Attribute.ATTACK_DAMAGE);
        var event = new HitBoxDamagedEvent(this,new Damage(who,new BukkitLocation(at.clone())),attackDamage==null ? 1 : (float)attackDamage.getValue());
        listener.handle(event);
        if (!event.isCancelled() && event.getDamage()>0) p.attack(target);
    }
    private record Damage(PlatformPlayer actor,PlatformLocation point) implements ModelDamageSource {
        public PlatformEntity getCausingEntity() { return actor; }
        public PlatformEntity getDirectEntity() { return actor; }
        public PlatformLocation getDamageLocation() { return point; }
        public PlatformLocation getSourceLocation() { return actor.location(); }
        public boolean isIndirect() { return false; }
        public float getFoodExhaustion() { return .1f; }
        public boolean scalesWithDifficulty() { return false; }
    }
}
