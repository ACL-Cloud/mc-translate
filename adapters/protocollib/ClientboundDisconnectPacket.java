package net.minecraft.network.protocol.common;

import com.comphenix.protocol.wrappers.WrappedChatComponent;
import net.minecraft.network.protocol.game.*;

public class ClientboundDisconnectPacket implements Frame {
    public WrappedChatComponent reason;
    public void transfer(Wire w) { reason=w.text(reason); }
}
