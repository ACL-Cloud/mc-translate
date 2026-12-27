package de.oliver.fancysitula.api.entities;

import de.oliver.fancysitula.api.packets.FS_ClientboundSetEntityDataPacket.EntityData;
import de.oliver.fancysitula.api.utils.entityData.FS_EntityData;
import java.util.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;

// The library's private counter starts at the same ID as the host's virtual entities.
public class FS_Entity {
    protected int id = Packets.nextId();
    protected UUID uuid = UUID.randomUUID();
    protected EntityType type;
    protected double x, y, z;
    protected float yaw, pitch, headYaw;
    protected int velocityX, velocityY, velocityZ, data;
    protected EntityData sharedFlagsData = new EntityData(FS_EntityData.SHARED_FLAGS,null);
    protected EntityData airSupplyData = new EntityData(FS_EntityData.AIR_SUPPLY,null);
    protected EntityData customNameData = new EntityData(FS_EntityData.CUSTOM_NAME,null);
    protected EntityData customNameVisibleData = new EntityData(FS_EntityData.CUSTOM_NAME_VISIBLE,null);
    protected EntityData silentData = new EntityData(FS_EntityData.SILENT,null);
    protected EntityData noGravityData = new EntityData(FS_EntityData.NO_GRAVITY,null);
    protected EntityData ticksFrozenData = new EntityData(FS_EntityData.TICKS_FROZEN,null);

    public FS_Entity(EntityType kind) { type = kind; }
    public List<EntityData> getEntityData() {
        return new ArrayList<>(List.of(sharedFlagsData,airSupplyData,customNameData,customNameVisibleData,
            silentData,noGravityData,ticksFrozenData));
    }
    public void setLocation(Location at) {
        setLocation(at.getX(),at.getY(),at.getZ());
        setRotation(at.getYaw(),at.getPitch());
    }
    public void setLocation(double a,double b,double c) { x=a; y=b; z=c; }
    public void setRotation(float horizontal,float vertical) { yaw=horizontal; pitch=vertical; }
    public void setVelocity(int a,int b,int c) { velocityX=a; velocityY=b; velocityZ=c; }
    public byte getSharedFlags() { return (byte)Objects.requireNonNullElse(sharedFlagsData.getValue(),(byte)0); }
    public void setSharedFlags(byte value) { sharedFlagsData.setValue(value); }
    public byte getAirSupply() { return (byte)Objects.requireNonNullElse(airSupplyData.getValue(),(byte)0); }
    public void setAirSupply(byte value) { airSupplyData.setValue(value); }
    @SuppressWarnings("unchecked")
    public Optional<Component> getCustomName() { return (Optional<Component>)Objects.requireNonNullElse(customNameData.getValue(),Optional.empty()); }
    public void setCustomName(Optional<Component> value) { customNameData.setValue(value); }
    public boolean getCustomNameVisible() { return (boolean)Objects.requireNonNullElse(customNameVisibleData.getValue(),false); }
    public void setCustomNameVisible(boolean value) { customNameVisibleData.setValue(value); }
    public boolean getSilent() { return (boolean)Objects.requireNonNullElse(silentData.getValue(),false); }
    public void setSilent(boolean value) { silentData.setValue(value); }
    public boolean getNoGravity() { return (boolean)Objects.requireNonNullElse(noGravityData.getValue(),false); }
    public void setNoGravity(boolean value) { noGravityData.setValue(value); }
    public int getTicksFrozen() { return (int)Objects.requireNonNullElse(ticksFrozenData.getValue(),0); }
    public void setTicksFrozen(int value) { ticksFrozenData.setValue(value); }
    public int getId() { return id; }
    public void setId(int value) { id = value; }
    public int getVelocityX() { return velocityX; }
    public void setVelocityX(int value) { velocityX = value; }
    public int getVelocityY() { return velocityY; }
    public void setVelocityY(int value) { velocityY = value; }
    public int getVelocityZ() { return velocityZ; }
    public void setVelocityZ(int value) { velocityZ = value; }
    public int getData() { return data; }
    public void setData(int value) { data = value; }
    public UUID getUuid() { return uuid; }
    public void setUuid(UUID value) { uuid = value; }
    public EntityType getType() { return type; }
    public void setType(EntityType value) { type = value; }
    public double getX() { return x; }
    public void setX(double value) { x = value; }
    public double getY() { return y; }
    public void setY(double value) { y = value; }
    public double getZ() { return z; }
    public void setZ(double value) { z = value; }
    public float getYaw() { return yaw; }
    public void setYaw(float value) { yaw = value; }
    public float getPitch() { return pitch; }
    public void setPitch(float value) { pitch = value; }
    public float getHeadYaw() { return headYaw; }
    public void setHeadYaw(float value) { headYaw = value; }
}
