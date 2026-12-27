package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundTeleportEntityPacket;
import nativehost.Packets;
import org.bukkit.Location;

public final class ClientboundTeleportEntityPacketImpl extends FS_ClientboundTeleportEntityPacket {
    public ClientboundTeleportEntityPacketImpl(int id, double x, double y, double z, float yaw, float pitch, boolean ground) { super(id, x, y, z, yaw, pitch, ground); }

    @Override public Object createPacket() {
        return Packets.teleport(entityId,new Location(null,x,y,z,yaw,pitch),null,0,onGround);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
