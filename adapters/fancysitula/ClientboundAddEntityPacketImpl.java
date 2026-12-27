package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundAddEntityPacket;
import nativehost.Packets;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.util.Vector;

public final class ClientboundAddEntityPacketImpl extends FS_ClientboundAddEntityPacket {
    public ClientboundAddEntityPacketImpl(int id, UUID uid, EntityType type, double x, double y, double z, float yaw, float pitch, float head, int vx, int vy, int vz, int data) { super(id, uid, type, x, y, z, yaw, pitch, head, vx, vy, vz, data); }

    @Override public Object createPacket() {
        return Packets.add(entityId, entityUUID, entityType, new Location(null,x,y,z,yaw,pitch), headYaw, data,
            new Vector(velocityX/8000d, velocityY/8000d, velocityZ/8000d));
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
