package net.minecraft.network.protocol.game;

import java.util.*;

class ClientboundPlayerInfoRemovePacket implements Frame {
    public List<UUID> ids=new ArrayList<>();
    public void transfer(Wire w) {
        int n=w.count(ids.size());
        for (int i=0;i<n;i++) if (w.read) ids.add(w.uuid(null)); else w.uuid(ids.get(i));
    }
}
