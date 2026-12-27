package net.minecraft.network.chat;

import com.google.gson.JsonElement;
import com.mojang.serialization.*;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class ComponentSerialization {
    public static final Codec<Component> CODEC=new Codec<>() {
        public DataResult<Object> encodeStart(DynamicOps<?> ops,Component value) {
            var text=net.kyori.adventure.text.Component.text(value.getString());
            return new DataResult<>(GsonComponentSerializer.gson().serializeToTree(text));
        }
        public DataResult<Component> parse(DynamicOps<?> ops,Object value) {
            if (!(value instanceof JsonElement json)) return new DataResult<>(null);
            var text=GsonComponentSerializer.gson().deserializeFromTree(json);
            return new DataResult<>(Component.literal(PlainTextComponentSerializer.plainText().serialize(text)));
        }
    };
}
