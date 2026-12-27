package nativehost;

import java.util.regex.Pattern;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** Texts with section signs, read like the game: a colour takes away bold, italic and the others written just before it. */
final class OldText {
    private static final Pattern LOST = Pattern.compile("(?i)(?:\u00a7[k-o])+(?=\u00a7[0-9a-frx])");
    private OldText() {}

    static TextComponent read(String s) { return LegacyComponentSerializer.legacySection().deserialize(s == null ? "" : LOST.matcher(s).replaceAll("")); }
}
