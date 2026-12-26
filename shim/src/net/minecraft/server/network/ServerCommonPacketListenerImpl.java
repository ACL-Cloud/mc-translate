package net.minecraft.server.network;

import net.minecraft.network.Connection;

public abstract class ServerCommonPacketListenerImpl implements net.minecraft.network.PacketListener {
    public final Connection connection;
    protected ServerCommonPacketListenerImpl(Connection connection) { this.connection = connection; }
}
