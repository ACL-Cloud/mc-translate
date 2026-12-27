package net.minecraft.network.protocol.common;


import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;

public class ClientboundDisconnectPacket implements Frame {
    public Component reason;
    public void transfer(Wire w) { reason=w.component(reason); }
}
