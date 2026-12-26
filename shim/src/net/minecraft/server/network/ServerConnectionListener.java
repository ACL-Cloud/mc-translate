package net.minecraft.server.network;

import io.netty.channel.ChannelFuture;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;

/** Lists plugins replace or walk through to reach client connections. */
public class ServerConnectionListener {
    // Plugins find both by their position.
    private List<ChannelFuture> channels = Collections.synchronizedList(new ArrayList<>());
    final List<Connection> connections = Collections.synchronizedList(new ArrayList<>());
    private final MinecraftServer server;

    public ServerConnectionListener(MinecraftServer server) { this.server = server; }
    public List<ChannelFuture> channels() { return channels; }
    public List<Connection> getConnections() { return connections; }
    public MinecraftServer getServer() { return server; }
}
