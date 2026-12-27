package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundPlayerInfoRemovePacket;
import nativehost.Packets;
import java.util.List;
import java.util.UUID;

public final class ClientboundPlayerInfoRemovePacketImpl extends FS_ClientboundPlayerInfoRemovePacket {
    public ClientboundPlayerInfoRemovePacketImpl(List<UUID> ids) { super(ids); }

    @Override public Object createPacket() {
        return Packets.forget(uuids);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
