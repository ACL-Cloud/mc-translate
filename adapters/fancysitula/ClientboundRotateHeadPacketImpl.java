package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundRotateHeadPacket;
import nativehost.Packets;

public final class ClientboundRotateHeadPacketImpl extends FS_ClientboundRotateHeadPacket {
    public ClientboundRotateHeadPacketImpl(int id, float angle) { super(id, angle); }

    @Override public Object createPacket() {
        return Packets.head(entityId,headYaw);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
