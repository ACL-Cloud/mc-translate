package net.citizensnpcs.api.util;

import java.io.File;
import java.util.*;
import java.util.function.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.citizensnpcs.api.npc.NPC;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

// Use the server's Adventure instead of loading a second, relocated copy at runtime.
public final class Messaging {
    private static boolean debug, reset = true;
    private static String message = "<green>", highlight = "<yellow>", error = "<red>";
    private static final LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
    private static final Pattern LINE = Pattern.compile("<br>|\n"), KEY = Pattern.compile("^[a-zA-Z0-9]+\\.[a-zA-Z0-9]+\\.[a-zA-Z0-9.]+"),
        HEX = Pattern.compile("(?i)§x((?:§[0-9a-f]){6})"), HASH = Pattern.compile("(?i)&(#[0-9a-f]{6})"), CODE = Pattern.compile("(?i)§([0-9a-fk-or])|<([0-9a-f])>"),
        COLOR = Pattern.compile("(?i)<(?:" + String.join("|", NamedTextColor.NAMES.keys()) + "|#[a-f0-9]{6})>");
    private static final Map<ChatColor,String> TAGS = new EnumMap<>(Map.of(ChatColor.STRIKETHROUGH, "<st>", ChatColor.UNDERLINE, "<u>", ChatColor.MAGIC, "<obf>",
        ChatColor.ITALIC, "<i>", ChatColor.BOLD, "<b>", ChatColor.RESET, "<reset>"));
    private static final TagResolver PLAIN = TagResolver.resolver("csr", Tag.styling(s -> { for (var d : TextDecoration.values()) s.decoration(d, false); }));
    private static final MiniMessage MINI = MiniMessage.builder().editTags(t -> t.resolver(PLAIN)).build();
    private static final MiniMessage LOOKS = MiniMessage.builder().tags(TagResolver.resolver(PLAIN, StandardTags.clickEvent(), StandardTags.color(), StandardTags.rainbow(),
        StandardTags.reset(), StandardTags.gradient(), StandardTags.transition(), StandardTags.decorations(), StandardTags.font())).build();

    public static void configure(File file, boolean enabled, boolean resets, String normal, String accent,
                                 String failure, BiConsumer<Player,Object> sender) {
        debug = enabled;
        reset = resets;
        message = normal.replace("<a>", "<green>");
        highlight = accent.replace("<e>", "<yellow>");
        error = failure.replace("<c>", "<red>");
    }
    public static String convertLegacyCodes(String text) {
        if (text == null) return null;
        String s = HEX.matcher(ChatColor.translateAlternateColorCodes('&', text)).replaceAll(m -> "<#" + m.group(1).replace("§", "") + ">");
        s = CODE.matcher(HASH.matcher(s).replaceAll("<$1>")).replaceAll(m -> {
            ChatColor c = ChatColor.getByChar((m.group(1) == null ? m.group(2) : m.group(1)).toLowerCase(Locale.ROOT));
            return TAGS.getOrDefault(c, "<" + c.name().toLowerCase(Locale.ROOT) + ">");
        });
        return reset ? COLOR.matcher(s).replaceAll("$0<csr>") : s;
    }
    /** The usual colour, and the marks of the texts: [[ something worth seeing, {{ something wrong, ]] the usual colour again. */
    private static String pretty(String text) {
        String trimmed = ChatColor.translateAlternateColorCodes('&', text.trim());
        if (!trimmed.isEmpty() && (trimmed.charAt(0) != ChatColor.COLOR_CHAR || trimmed.length() < 2 || ChatColor.getByChar(trimmed.charAt(1)) == null)) text = message + text;
        return LINE.matcher(text).replaceAll("<reset><br>]]").replace("[[", highlight).replace("{{", error).replace("]]", message);
    }
    private static Component render(String text) { return MINI.deserialize(convertLegacyCodes(text)); }
    public static Object test(String text) { return render(text); }
    public static Object minecraftComponentFromRawMessage(String text) { return render(text); }
    public static String parseComponents(String text) { return legacy.serialize(render(text)); }
    public static List<String> parseComponentsList(String text) { return LINE.splitAsStream(text).map(Messaging::parseComponents).toList(); }
    public static String stripColor(String text) { return text == null ? null : ChatColor.stripColor(LOOKS.stripTags(convertLegacyCodes(text))); }
    public static String tryTranslate(Object value) {
        String s = Objects.toString(value, "");
        return KEY.matcher(s).find() ? tr(s) : s;
    }
    public static String tr(String key, Object... args) { return pretty(Translator.translate(key, args)); }
    private static String join(Object... args) { return Arrays.stream(args).map(String::valueOf).collect(Collectors.joining(" ")); }
    private static void say(CommandSender to, String text, boolean pretty) {
        for (String line : LINE.split(text, -1)) to.sendMessage(render(pretty ? pretty(line) : line));
    }
    public static void send(CommandSender to, Object... args) { say(to, join(args), true); }
    public static void sendColorless(CommandSender to, Object... args) { say(to, join(args), false); }
    public static void sendError(CommandSender to, Object... args) { send(to, error + join(args)); }
    public static void sendErrorTr(CommandSender to, String key, Object... args) { send(to, error + Translator.translate(key, args)); }
    public static void sendTr(CommandSender to, String key, Object... args) { say(to, Translator.translate(key, args), true); }
    public static void sendTrColorless(CommandSender to, String key, Object... args) { say(to, Translator.translate(key, args), false); }
    public static void sendWithNPC(CommandSender to, Object arg, NPC npc) { say(to, Placeholders.replace(arg.toString(), to, npc), true); }
    public static void sendWithNPCColorless(CommandSender to, Object arg, NPC npc) { say(to, Placeholders.replace(arg.toString(), to, npc), false); }
    public static boolean isDebugging() { return debug; }
    public static void debug(Object... args) { if (debug) log(args); }
    public static void idebug(Supplier<String> s) { if (debug) log(s.get()); }
    public static void log(Object... args) { Bukkit.getLogger().info("[Citizens] " + join(args)); }
    public static void logTr(String key, Object... args) { log(Translator.translate(key, args)); }
    public static void warn(Object... args) { Bukkit.getLogger().warning("[Citizens] " + join(args)); }
    public static void severe(Object... args) { Bukkit.getLogger().severe("[Citizens] " + join(args)); }
    public static void severeTr(String key, Object... args) { severe(Translator.translate(key, args)); }
}
