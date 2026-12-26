package net.minecraft.network;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import java.net.SocketAddress;

/** A client connection, as plugins look for it. Last handler of its pipeline. */
public class Connection extends SimpleChannelInboundHandler<Object> {
    public Channel channel;
    public SocketAddress address;

    /** Login or game receiver. */
    public volatile PacketListener packetListener;
    public java.util.UUID spoofedUUID;

    public Connection(Channel channel, SocketAddress address) { this.channel = channel; this.address = address; }

    // What reaches the end was already given back to the server by the decoder.
    @Override protected void channelRead0(ChannelHandlerContext ctx, Object msg) {}
    public SocketAddress getRemoteAddress() { return address; }
    public boolean isConnected() { return channel != null && channel.isOpen(); }
}
