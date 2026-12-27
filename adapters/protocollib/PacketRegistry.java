package com.comphenix.protocol.injector.packet;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.wrappers.WrappedStreamCodec;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.Frame;

public class PacketRegistry {
    private static final Map<Class<?>,PacketType> TYPES=new HashMap<>();
    private static final Map<PacketType,Class<?>> CLASSES=new HashMap<>();
    private static final Map<Class<?>,WrappedStreamCodec> CODECS=new HashMap<>();
    private static final Set<PacketType> SERVER=new HashSet<>(),CLIENT=new HashSet<>();
    protected static volatile Register REGISTER=new Register();
    static { for (var f:Frame.FORMATS) REGISTER.registerPacket(f.type(),f.handle(),f.type().getSender(),null); }
    public static synchronized void synchronize() {}
    public static synchronized WrappedStreamCodec getStreamCodec(Class<?> c) {
        if (!TYPES.containsKey(c)) return null;
        return CODECS.computeIfAbsent(c,key->new WrappedStreamCodec(new StreamCodec<ByteBuf,Object>() {
            public Object decode(ByteBuf b) { return Frame.decode(TYPES.get(key),b); }
            public void encode(ByteBuf b,Object packet) { Frame.encode(packet,b); }
        }));
    }
    public static boolean isSupported(PacketType type) { return CLASSES.containsKey(type); }
    public static Set<PacketType> getServerPacketTypes() { return Collections.unmodifiableSet(SERVER); }
    public static Set<PacketType> getClientPacketTypes() { return Collections.unmodifiableSet(CLIENT); }
    public static Class<?> getPacketClassFromType(PacketType type,boolean vanilla) { return getPacketClassFromType(type); }
    public static Optional<Class<?>> tryGetPacketClass(PacketType type) { return Optional.ofNullable(CLASSES.get(type)); }
    public static Class<?> getPacketClassFromType(PacketType type) { return tryGetPacketClass(type).orElseThrow(); }
    public static PacketType getPacketType(Class<?> c) { return TYPES.get(c); }
    public static PacketType getPacketType(PacketType.Protocol protocol,Class<?> c) {
        PacketType t=TYPES.get(c); return t!=null && t.getProtocol()==protocol ? t : null;
    }
    public static PacketType getPacketType(Class<?> c,PacketType.Sender sender) {
        PacketType t=TYPES.get(c); return t!=null && t.getSender()==sender ? t : null;
    }
    public static class Register {
        private Register() {}
        private final List<MapContainer> containers=new ArrayList<>();
        public void registerPacket(PacketType t,Class<?> c,PacketType.Sender side,WrappedStreamCodec codec) {
            TYPES.put(c,t); CLASSES.put(t,c); (t.isServer()?SERVER:CLIENT).add(t);
            if (codec!=null) CODECS.put(c,codec);
        }
        public void addContainer(MapContainer c) { containers.add(c); }
        public boolean isOutdated() { return containers.stream().anyMatch(MapContainer::hasChanged); }
    }
}
