package net.kyori.adventure.text.serializer.plain;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.ComponentSerializer;

/** The former name of PlainTextComponentSerializer, still used by plugins and removed from the library. */
@Deprecated
public class PlainComponentSerializer implements ComponentSerializer<Component, TextComponent, String> {
    private static final PlainComponentSerializer INSTANCE = new PlainComponentSerializer();
    public static PlainComponentSerializer plain() { return INSTANCE; }
    @Override public TextComponent deserialize(String input) { return PlainTextComponentSerializer.plainText().deserialize(input); }
    @Override public String serialize(Component component) { return PlainTextComponentSerializer.plainText().serialize(component); }
}
