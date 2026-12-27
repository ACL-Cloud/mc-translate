package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundClearDialogPacket;
import nativehost.Packets;

public final class ClientboundClearDialogPacketImpl extends FS_ClientboundClearDialogPacket {
    public ClientboundClearDialogPacketImpl() { super(); }

    @Override public Object createPacket() {
        return Packets.clearDialog();
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
