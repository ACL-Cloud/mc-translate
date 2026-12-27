package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.UUID;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.entity.BaseEntity;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import kr.toxicity.model.api.tracker.ModelRotation;
import nativehost.Packets;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static kr.toxicity.model.bukkit.nms.v26_R4.PacketBundlerImpl.add;

public final class ModelDisplayImpl implements ModelDisplay {
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    private final double offset;
    private Location at;
    private ItemStack item;
    private boolean invisible, hidden, glowing, effectGlow, dirty = true;
    private int glowColor = -1, brightness = -1, duration, context = PlatformItemTransform.FIXED.ordinal(), billboard;
    private float range = 1, shadow;

    ModelDisplayImpl(PlatformLocation location,double offset) {
        this.offset = offset;
        at = ((BukkitLocation)location).source().clone();
        at.setPitch(0); at.setYaw(0);
    }
    public int id() { return id; }
    public UUID uuid() { return uuid; }
    public boolean invisible() { return invisible || hidden; }
    public void invisible(boolean value) { if (invisible!=value) { invisible=value; dirty=true; } }
    public void syncPotionEffect(BaseEntity entity) {
        if (hidden!=entity.invisible() || effectGlow!=entity.glow()) {
            hidden=entity.invisible(); effectGlow=entity.glow(); dirty=true;
        }
    }
    public void rotate(ModelRotation rotation,PacketBundler packets) {
        at.setYaw(rotation.y()); at.setPitch(rotation.x());
        add(packets,Packets.rotate(id,at.getYaw(),at.getPitch(),false));
    }
    public void syncPosition(PlatformLocation location) {
        at.setWorld(((BukkitLocation)location).source().getWorld());
        at.setX(location.x()); at.setY(location.y()); at.setZ(location.z());
    }
    public void spawn(boolean show,PacketBundler packets) {
        add(packets,Packets.add(id,uuid,EntityType.ITEM_DISPLAY,at.clone().add(0,offset,0),at.getYaw(),0,null));
        sendEntityData(show,packets);
    }
    public void remove(PacketBundler packets) { add(packets,Packets.remove(id)); }
    public void teleport(PlatformLocation location,PacketBundler packets) {
        syncPosition(location);
        add(packets,Packets.teleport(id,at,null,0,false));
    }
    public void sendPosition(BaseEntity entity,PacketBundler packets) { teleport(entity.location(),packets); }
    public void item(PlatformItemStack value) { item = value==null ? null : ((BukkitItemStack)value).source().clone(); dirty=true; }
    public void moveDuration(int ticks) { duration=Math.clamp(ticks,0,59); dirty=true; }
    public void display(PlatformItemTransform value) { context=value.ordinal(); dirty=true; }
    public void brightness(int block,int sky) {
        brightness = block<0 || sky<0 ? -1 : (Math.min(block,15)<<4) | (Math.min(sky,15)<<20);
        dirty=true;
    }
    public void viewRange(float value) { range=value; dirty=true; }
    public void shadowRadius(float value) { shadow=value; dirty=true; }
    public void glow(boolean value) { glowing=value; dirty=true; }
    public void glowColor(int value) { glowColor=value; dirty=true; }
    public void billboard(PlatformBillboard value) { billboard=value.ordinal(); dirty=true; }
    public void sendDirtyEntityData(PacketBundler packets) {
        if (dirty) { sendEntityData(!invisible(),packets); dirty=false; }
    }
    public void sendEntityData(boolean visible,PacketBundler packets) {
        add(packets,new Packets.Meta(id).bits(0,(glowing || effectGlow) ? 64 : 0).bool(5,true)
            .integer(10,duration).bits(15,billboard).integer(16,brightness).decimal(17,range)
            .decimal(18,shadow).integer(22,glowColor).item(23,visible ? item : null).bits(24,context).build());
    }
    public DisplayTransformer createTransformer() {
        // Per-viewer animations must not share the last keyframe.
        return new DisplayTransformer() {
            private byte[] frame;
            public void transform(int ticks,Vector3f pos,Vector3f scale,Quaternionf q,AnimationBundler bundles) {
                frame = new Packets.Meta(id).integer(8,0).integer(9,Math.max(0,ticks))
                    .vector(11,pos.x,pos.y,pos.z).vector(12,scale.x,scale.y,scale.z)
                    .quaternion(13,q.x,q.y,q.z,q.w).build();
                sendTransformation(bundles.standard());
            }
            public void sendTransformation(PacketBundler packets) { if (frame!=null) add(packets,frame); }
        };
    }
}
