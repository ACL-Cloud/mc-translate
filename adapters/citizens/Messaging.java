package net.citizensnpcs.api.util;

import java.io.File;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;
import net.citizensnpcs.api.npc.NPC;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

// Use the server's Adventure instead of loading a second, relocated copy at runtime.
public final class Messaging {
    private static boolean debug;
    private static String message = "<green>", highlight = "<yellow>", error = "<red>";
    private static final LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();

    public static void configure(File file, boolean enabled, boolean reset, String normal, String accent,
                                 String failure, BiConsumer<Player,Object> sender) {
        debug = enabled;
        message = normal.replace("<a>", "<green>");
        highlight = accent.replace("<e>", "<yellow>");
        error = failure.replace("<c>", "<red>");
    }
    public static String convertLegacyCodes(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }
    private static Component render(String text) {
        String value = convertLegacyCodes(text.replace("<a>", message).replace("<e>", highlight)
            .replace("<c>", error).replace("<br>", "\n"));
        if (value.indexOf('§') >= 0) return legacy.deserialize(value.replaceAll("<[0-9a-fk-or]>", ""));
        return MiniMessage.miniMessage().deserialize(value);
    }
    public static Object test(String text) { return render(text); }
    public static Object minecraftComponentFromRawMessage(String text) { return render(text); }
    public static String parseComponents(String text) { return legacy.serialize(render(text)); }
    public static List<String> parseComponentsList(String text) { return parseComponents(text).lines().toList(); }
    public static String stripColor(String text) { return text == null ? null : ChatColor.stripColor(parseComponents(text)); }
    public static String tryTranslate(Object value) {
        String s = Objects.toString(value, "");
        return s.startsWith("citizens.") ? Translator.translate(s) : s;
    }
    public static String tr(String key, Object... args) { return parseComponents(Translator.translate(key, args)); }
    private static String join(Object... args) {
        return Arrays.stream(args).map(Messaging::tryTranslate).collect(Collectors.joining(" "));
    }
    public static void send(CommandSender to, Object... args) { to.sendMessage(render(join(args))); }
    public static void sendColorless(CommandSender to, Object... args) { to.sendMessage(stripColor(join(args))); }
    public static void sendError(CommandSender to, Object... args) { to.sendMessage(render(error + join(args))); }
    public static void sendErrorTr(CommandSender to, String key, Object... args) { sendError(to, Translator.translate(key, args)); }
    public static void sendTr(CommandSender to, String key, Object... args) { send(to, Translator.translate(key, args)); }
    public static void sendTrColorless(CommandSender to, String key, Object... args) { sendColorless(to, Translator.translate(key, args)); }
    public static void sendWithNPC(CommandSender to, Object arg, NPC npc) { send(to, Placeholders.replace(tryTranslate(arg), to, npc)); }
    public static void sendWithNPCColorless(CommandSender to, Object arg, NPC npc) { sendColorless(to, Placeholders.replace(tryTranslate(arg), to, npc)); }
    public static boolean isDebugging() { return debug; }
    public static void debug(Object... args) { if (debug) log(args); }
    public static void idebug(Supplier<String> s) { if (debug) log(s.get()); }
    public static void log(Object... args) { Bukkit.getLogger().info(join(args)); }
    public static void logTr(String key, Object... args) { log(tr(key, args)); }
    public static void warn(Object... args) { Bukkit.getLogger().warning(join(args)); }
    public static void severe(Object... args) { Bukkit.getLogger().severe(join(args)); }
    public static void severeTr(String key, Object... args) { severe(tr(key, args)); }
}
