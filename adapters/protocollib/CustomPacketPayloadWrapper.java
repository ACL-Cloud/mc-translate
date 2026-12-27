package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.reflect.EquivalentConverter;

public final class CustomPacketPayloadWrapper {
    private final MinecraftKey id;
    private final byte[] payload;
    public CustomPacketPayloadWrapper(byte[] bytes,MinecraftKey id) { this.id=id; payload=bytes; }
    public static Class<?> getCustomPacketPayloadClass() { return CustomPacketPayloadWrapper.class; }
    public static EquivalentConverter<CustomPacketPayloadWrapper> getConverter() { return Converters.passthrough(CustomPacketPayloadWrapper.class); }
    public static CustomPacketPayloadWrapper fromUnknownPayload(Object o) { return (CustomPacketPayloadWrapper)o; }
    public byte[] getPayload() { return payload; }
    public MinecraftKey getId() { return id; }
    public Object newHandle() { return this; }
}
