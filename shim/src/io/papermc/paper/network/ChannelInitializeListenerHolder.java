package io.papermc.paper.network;

import io.netty.channel.Channel;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.key.Key;

/** Plugins that want to see new client connections. */
public final class ChannelInitializeListenerHolder {
    private static final Map<Key, ChannelInitializeListener> LISTENERS = new ConcurrentHashMap<>();
    private ChannelInitializeListenerHolder() {}
    public static boolean hasListener(Key key) { return LISTENERS.containsKey(key); }
    public static void addListener(Key key, ChannelInitializeListener listener) { LISTENERS.put(key, listener); }
    public static ChannelInitializeListener removeListener(Key key) { return LISTENERS.remove(key); }
    public static Map<Key, ChannelInitializeListener> getListeners() { return Map.copyOf(LISTENERS); }
    public static void callListeners(Channel channel) { for (ChannelInitializeListener l : LISTENERS.values()) l.afterInitChannel(channel); }
}
