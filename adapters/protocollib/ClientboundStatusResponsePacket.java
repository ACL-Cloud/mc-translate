package net.minecraft.network.protocol.status;

import com.comphenix.protocol.wrappers.WrappedServerPing;
import net.minecraft.network.protocol.game.*;

public class ClientboundStatusResponsePacket implements Frame {
    public WrappedServerPing status=new WrappedServerPing();
    public void transfer(Wire w) {
        if (w.reading()) status=WrappedServerPing.fromJson(w.str(null)); else w.str(status.toJson());
    }
}
