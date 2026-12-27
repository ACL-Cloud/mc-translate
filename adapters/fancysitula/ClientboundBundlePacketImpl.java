package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.*;
import java.util.*;
import nativehost.Packets;

public final class ClientboundBundlePacketImpl extends FS_ClientboundBundlePacket {
    public ClientboundBundlePacketImpl(List<FS_ClientboundPacket> list) { super(list); }

    @Override public List<byte[]> createPacket() {
        List<byte[]> result = new ArrayList<>();
        for (var packet : packets) {
            if (packet instanceof ClientboundBundlePacketImpl bundle) result.addAll(bundle.createPacket());
            else if (packet.createPacket() instanceof byte[] bytes) result.add(bytes);
        }
        return result;
    }

    @Override protected void sendPacketTo(FS_RealPlayer player) {
        Packets.bundle(player.getBukkitPlayer(),createPacket());
    }
}
