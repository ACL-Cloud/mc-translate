package net.minecraft.network.chat;

import io.netty.buffer.ByteBuf;
import nativehost.Packets;

public final class Component implements com.mojang.brigadier.Message {
    private final net.kyori.adventure.text.Component value;
    private final byte[] original;
    public Component(net.kyori.adventure.text.Component value) { this(value,null); }
    public Component(net.kyori.adventure.text.Component value,byte[] original) {
        this.value=value; this.original=original;
    }
    public static Component literal(String value) { return new Component(net.kyori.adventure.text.Component.text(value)); }
    public net.kyori.adventure.text.Component adventure() { return value; }
    public void write(ByteBuf out) {
        // Preserve the original NBT types and key order until a listener replaces the component.
        if (original!=null) out.writeBytes(original);
        else Packets.writeText(out,value);
    }
    public boolean equals(Object other) { return other instanceof Component c && value.equals(c.value); }
    public int hashCode() { return value.hashCode(); }
    public String getString() {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(value);
    }
    public String toString() { return value.toString(); }
}
