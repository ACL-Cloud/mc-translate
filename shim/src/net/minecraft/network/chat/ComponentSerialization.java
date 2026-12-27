package net.minecraft.network.chat;

import com.google.gson.JsonElement;
import com.mojang.serialization.*;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

public final class ComponentSerialization {
    public static final Codec<Component> CODEC=new Codec<>() {
        public DataResult<Object> encodeStart(DynamicOps<?> ops,Component value) {
            return new DataResult<>(GsonComponentSerializer.gson().serializeToTree(value.adventure()));
        }
        public DataResult<Component> parse(DynamicOps<?> ops,Object value) {
            if (!(value instanceof JsonElement json)) return new DataResult<>(null);
            return new DataResult<>(new Component(GsonComponentSerializer.gson().deserializeFromTree(json)));
        }
    };
}
