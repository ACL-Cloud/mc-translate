package net.minecraft.network.chat;

import com.mojang.brigadier.Message;

public final class ComponentUtils {
    public static Component fromMessage(Message msg) {
        return msg instanceof Component c ? c : Component.literal(msg.getString());
    }
}
