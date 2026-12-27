package net.minecraft.network.chat;

public interface Component extends com.mojang.brigadier.Message {
    static Component literal(String value) { return () -> value; }
}
