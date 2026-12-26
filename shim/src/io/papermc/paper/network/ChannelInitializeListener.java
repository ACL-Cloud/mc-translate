package io.papermc.paper.network;

import io.netty.channel.Channel;

/** Called with every new client connection. */
@FunctionalInterface
public interface ChannelInitializeListener {
    void afterInitChannel(Channel channel);
}
