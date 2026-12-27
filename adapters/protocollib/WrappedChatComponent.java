package com.comphenix.protocol.wrappers;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public class WrappedChatComponent extends AbstractWrapper implements ClonableWrapper {
    private WrappedChatComponent(Object value) {
        super(net.minecraft.network.chat.Component.class);
        setHandle(value instanceof Component c ? new net.minecraft.network.chat.Component(c) : value);
    }
    public static WrappedChatComponent fromHandle(Object value) { return value == null ? null : new WrappedChatComponent(value); }
    public static WrappedChatComponent fromJson(String json) { return fromHandle(GsonComponentSerializer.gson().deserialize(json)); }
    public static WrappedChatComponent fromText(String text) { return fromHandle(Component.text(text)); }
    public static WrappedChatComponent[] fromChatMessage(String text) {
        return text.lines().map(WrappedChatComponent::fromLegacyText).toArray(WrappedChatComponent[]::new);
    }
    public static WrappedChatComponent fromLegacyText(String text) {
        return fromHandle(LegacyComponentSerializer.legacySection().deserialize(text));
    }
    public String getJson() { return GsonComponentSerializer.gson().serialize(((net.minecraft.network.chat.Component)handle).adventure()); }
    public void setJson(String json) { setHandle(fromJson(json).handle); }
    public WrappedChatComponent deepClone() { return fromHandle(handle); }
    public String toString() { return getJson(); }
}
