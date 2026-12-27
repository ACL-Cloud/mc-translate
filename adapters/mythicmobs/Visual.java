package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.api.adapters.AbstractPlayer;
import io.lumine.mythic.api.volatilecode.virtual.*;
import java.util.*;
import nativehost.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.*;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

@SuppressWarnings({"rawtypes","unchecked"})
final class Visual extends PacketEntityRenderer implements PacketArmorStand.PacketArmorStandEntityRenderer,
        PacketFallingBlock.PacketFallingBlockEntityRenderer,PacketItem.PacketItemEntityRenderer,
        PacketBlockDisplay.PacketBlockDisplayEntityRenderer,PacketItemDisplay.PacketItemDisplayEntityRenderer,
        PacketTextDisplay.PacketTextDisplayEntityRenderer {
    private final EntityType type;
    private final PacketEntity<?> model;
    Visual(PacketEntity<?> model,EntityType type) {
        super(model);
        this.model=model;
        this.type=type;
        renderDataPerPlayer=type==EntityType.TEXT_DISPLAY;
    }
    private static void append(List<byte[]> out,Object packet) {
        if (packet instanceof byte[] bytes) out.add(bytes);
        else if (packet instanceof Iterable<?> group) for (Object child : group) append(out,child);
    }
    protected Object bundlePackets(Object group) { return group; }
    public void sendPacket(AbstractPlayer viewer,Object packet) {
        if (packet instanceof byte[] raw) Packets.send(adapt(viewer),raw);
        else {
            var out=new ArrayList<byte[]>();
            append(out,packet);
            Packets.bundle(adapt(viewer),out);
        }
    }
    protected Collection<Object> getSpawnPackets(AbstractPlayer viewer) {
        return List.of(createSpawnPacket(),createDataPacket(viewer,true));
    }
    protected Object createSpawnPacket() {
        var p=model.getLocation().peek();
        var pos=new Location(adapt(model.getWorld()),p.x(),p.y(),p.z(),model.getYaw().peek(),model.getPitch().peek());
        int state=model instanceof PacketFallingBlock<?> f ? MythicWire.state(f.getBlockData().peek()) : 0;
        return Packets.add(entityId,uniqueId,type,pos,pos.getYaw(),state,null);
    }
    protected Object createRemovePacket() { return Packets.remove(entityId); }
    protected Object createVelocityPacket(double x,double y,double z) { return Packets.velocity(entityId,new Vector(x,y,z)); }
    protected Object createTeleportPacket(double x,double y,double z,float yaw,float pitch) {
        return Packets.sync(entityId,new Location(null,x,y,z,yaw,pitch),yaw,false);
    }
    protected Object createRelativePosPacket(double x,double y,double z) {
        return Packets.move(entityId,encodePos(x),encodePos(y),encodePos(z),null,false);
    }
    protected Object createRelativeRotPacket(float yaw,float pitch) { return Packets.rotate(entityId,yaw,pitch,false); }
    protected Object createRelativePosRotPacket(double x,double y,double z,float yaw,float pitch) {
        return Packets.move(entityId,encodePos(x),encodePos(y),encodePos(z),new Location(null,0,0,0,yaw,pitch),false);
    }
    protected Object createMountPacket(int vehicle) { return Packets.passengers(vehicle,entityId); }
    protected Object createPassengerPacket(int passenger) { return Packets.passengers(entityId,passenger); }
    public void collect(AbstractPlayer target) {
        sendPacket(target,MythicWire.collect(entityId,adapt(target).getEntityId(),1));
        destroy(target);
    }

    private static void display(Packets.Meta m,Integer delay,Integer duration,Vector3f shift,Vector3f scale,
            Quaternionf left,Quaternionf right,Display.Billboard billboard,Integer brightness,Float range,Float width,Float height) {
        if (delay!=null) m.integer(8,delay);
        if (duration!=null) m.integer(9,duration).integer(10,Math.clamp(duration,0,59));
        if (shift!=null) m.vector(11,shift.x,shift.y,shift.z);
        if (scale!=null) m.vector(12,scale.x,scale.y,scale.z);
        if (left!=null) m.quaternion(13,left.x,left.y,left.z,left.w);
        if (right!=null) m.quaternion(14,right.x,right.y,right.z,right.w);
        if (billboard!=null) m.bits(15,billboard.ordinal());
        if (brightness!=null) m.integer(16,brightness);
        if (range!=null) m.decimal(17,range);
        if (width!=null) m.decimal(20,width);
        if (height!=null) m.decimal(21,height);
    }
    protected Object createDataPacket(boolean force) { return createDataPacket(null,force); }
    protected Object createDataPacket(AbstractPlayer player,boolean force) {
        if (!force && !model.isDirty() && !renderDataPerPlayer) return null;
        if (!force) model.clearDirty();
        var m=new Packets.Meta(entityId).bool(5,!Boolean.TRUE.equals(model.getHasGravity().peek()));
        switch (model) {
            case PacketArmorStand<?> a -> {
                m.bits(0,32).bits(15,16|(a.isSmall()?1:0));
                if (a.isUpsideDown()) m.optional(2,Component.text("Dinnerbone"));
                var r=a.getRotation().peek();
                if (r!=null) m.rotations(16,(float)Math.toDegrees(r.getX()),(float)Math.toDegrees(r.getY()),(float)Math.toDegrees(r.getZ()));
                return List.of(m.build(),Packets.equipment(entityId,Collections.singletonMap(5,a.getHeadItem().peek())));
            }
            case PacketItem<?> item -> m.item(8,item.getItem().peek());
            case PacketBlockDisplay<?> d -> {
                display(m,d.getInterpolationDelay().peek(),d.getInterpolationDuration().peek(),d.getTranslation().peek(),
                    d.getScale().peek(),d.getRotationLeft().peek(),d.getRotationRight().peek(),
                    d.getBillboard().peek(),d.getBrightness().peek(),d.getViewRange().peek(),
                    d.getWidth().peek(),d.getHeight().peek());
                m.block(23,MythicWire.state(d.getBlockData().peek()));
            }
            case PacketItemDisplay<?> d -> {
                display(m,d.getInterpolationDelay().peek(),d.getInterpolationDuration().peek(),d.getTranslation().peek(),
                    d.getScale().peek(),d.getRotationLeft().peek(),d.getRotationRight().peek(),
                    d.getBillboard().peek(),d.getBrightness().peek(),d.getViewRange().peek(),
                    d.getWidth().peek(),d.getHeight().peek());
                var transform=d.getDisplayTransform().peek();
                m.item(23,d.getItem().peek()).bits(24,transform==null?0:transform.ordinal());
            }
            case PacketTextDisplay<?> d -> {
                display(m,d.getInterpolationDelay().peek(),d.getInterpolationDuration().peek(),d.getTranslation().peek(),
                    d.getScale().peek(),d.getRotationLeft().peek(),d.getRotationRight().peek(),
                    d.getBillboard().peek(),d.getBrightness().peek(),d.getViewRange().peek(),
                    d.getWidth().peek(),d.getHeight().peek());
                var text=d.getText().peek();
                if (text!=null && player!=null) m.component(23,Objects.requireNonNullElse(text.apply(player),Component.empty()));
                if (d.getLineWidth().peek()!=null) m.integer(24,d.getLineWidth().peek());
                if (d.getBackgroundColor().peek()!=null) m.integer(25,d.getBackgroundColor().peek().asARGB());
                if (d.getTextOpacity().peek()!=null) m.bits(26,d.getTextOpacity().peek());
            }
            default -> {}
        }
        return m.build();
    }
}
