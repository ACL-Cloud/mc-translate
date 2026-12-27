package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundAnimatePacket;
import nativehost.Packets;

public final class ClientboundAnimatePacketImpl extends FS_ClientboundAnimatePacket {
    public ClientboundAnimatePacketImpl(int id, int action) { super(id, action); }

    @Override public Object createPacket() {
        return switch (animationId) {
            case 0, 3 -> Packets.swing(entityId,animationId == 3);
            case 2, 4, 5 -> Packets.animate(entityId,animationId == 2 ? 0 : animationId-3);
            default -> Packets.event(entityId,2);
        };
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
