package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundPlayerInfoUpdatePacket;
import nativehost.Packets;
import java.util.*;

public final class ClientboundPlayerInfoUpdatePacketImpl extends FS_ClientboundPlayerInfoUpdatePacket {
    public ClientboundPlayerInfoUpdatePacketImpl(EnumSet<Action> flags, List<Entry> list) { super(flags, list); }

    @Override public Object createPacket() {
        int mask = 0;
        for (Action a : actions) mask |= 1 << a.ordinal();
        List<Packets.Profile> profiles = new ArrayList<>();
        for (Entry e : entries) {
            var profile = e.profile();
            var props = new ArrayList<Packets.Skin>();
            if (profile != null) profile.getProperties().values().forEach(s ->
                props.add(new Packets.Skin(s.name(),s.value(),s.signature())));
            profiles.add(new Packets.Profile(e.uuid(),profile == null ? "" : profile.getName(),props,
                e.gameMode() == null ? 0 : e.gameMode().getId(),e.listed(),e.latency(),e.displayName(),0,true));
        }
        return Packets.info(mask,profiles);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
