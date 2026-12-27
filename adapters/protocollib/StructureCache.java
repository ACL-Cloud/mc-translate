package com.comphenix.protocol.injector;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.injector.packet.PacketRegistry;
import com.comphenix.protocol.reflect.StructureModifier;
import io.netty.buffer.Unpooled;
import net.minecraft.network.protocol.game.Frame;

public class StructureCache {
    public static Object newPacket(Class<?> type) { return newPacket(PacketRegistry.getPacketType(type)); }
    public static boolean canCreateInstance(Class<?> type) {
        if (Frame.class.isAssignableFrom(type)) return PacketRegistry.getPacketType(type)!=null;
        try { return type.getConstructor()!=null; } catch (NoSuchMethodException ignored) { return false; }
    }
    public static Object newInstance(Class<?> type) {
        if (Frame.class.isAssignableFrom(type)) return newPacket(type);
        try { return type.getConstructor().newInstance(); }
        catch (ReflectiveOperationException e) { throw new IllegalArgumentException(type.getName(),e); }
    }
    public static Object newPacket(PacketType type) { return Frame.format(type).factory().get(); }
    public static StructureModifier<Object> getStructure(Class<?> type) { return new StructureModifier<>(type,Object.class,false); }
    public static StructureModifier<Object> getStructure(PacketType type) { return getStructure(PacketRegistry.getPacketClassFromType(type)); }
    public static Object newNullDataSerializer() { return Unpooled.buffer(); }
    public static boolean tryInitTrickDataSerializer() { return false; }
}
