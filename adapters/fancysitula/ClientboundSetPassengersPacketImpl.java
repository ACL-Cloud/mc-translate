package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetPassengersPacket;
import nativehost.Packets;
import java.util.List;

public final class ClientboundSetPassengersPacketImpl extends FS_ClientboundSetPassengersPacket {
    public ClientboundSetPassengersPacketImpl(int id, List<Integer> ids) { super(id, ids); }

    @Override public Object createPacket() {
        return Packets.passengers(entityId,passengers.stream().mapToInt(Integer::intValue).toArray());
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
