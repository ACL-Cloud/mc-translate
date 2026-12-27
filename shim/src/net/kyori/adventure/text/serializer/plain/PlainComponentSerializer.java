package net.kyori.adventure.text.serializer.plain;

import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.ComponentSerializer;

/** The name this serializer had before {@link PlainTextComponentSerializer}, still used by libraries plugins carry. */
public class PlainComponentSerializer implements ComponentSerializer<Component, TextComponent, String> {
    private final PlainTextComponentSerializer now;

    public PlainComponentSerializer() { this(PlainTextComponentSerializer.plainText()); }
    PlainComponentSerializer(PlainTextComponentSerializer now) { this.now = now; }
    public PlainComponentSerializer(Function<KeybindComponent, String> keys, Function<TranslatableComponent, String> translations) {
        this(PlainTextComponentSerializer.builder().flattener(ComponentFlattener.basic().toBuilder()
            .mapper(KeybindComponent.class, keys == null ? KeybindComponent::keybind : keys)
            .mapper(TranslatableComponent.class, translations == null ? TranslatableComponent::key : translations).build()).build());
    }
    public static PlainComponentSerializer plain() { return new PlainComponentSerializer(); }

    @Override public TextComponent deserialize(String text) { return now.deserialize(text); }
    @Override public String serialize(Component text) { return now.serialize(text); }
    public void serialize(StringBuilder out, Component text) { now.serialize(out, text); }
}
