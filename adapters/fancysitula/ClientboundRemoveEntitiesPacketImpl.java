package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundRemoveEntitiesPacket;
import nativehost.Packets;
import java.util.List;

public final class ClientboundRemoveEntitiesPacketImpl extends FS_ClientboundRemoveEntitiesPacket {
    public ClientboundRemoveEntitiesPacketImpl(List<Integer> ids) { super(ids); }

    @Override public Object createPacket() {
        return Packets.remove(entityIds.stream().mapToInt(Integer::intValue).toArray());
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
