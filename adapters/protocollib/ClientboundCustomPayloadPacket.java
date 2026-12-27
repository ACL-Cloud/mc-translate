package net.minecraft.network.protocol.common;

import com.comphenix.protocol.wrappers.*;
import net.minecraft.network.protocol.game.*;

public class ClientboundCustomPayloadPacket implements Frame {
    public CustomPacketPayloadWrapper payload=new CustomPacketPayloadWrapper(new byte[0],new MinecraftKey("brand"));
    public void transfer(Wire w) { payload=w.payload(payload); }
}
