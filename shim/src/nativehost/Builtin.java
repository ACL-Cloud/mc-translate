package nativehost;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import io.papermc.paper.plugin.configuration.PluginMeta;

/** /plugins and /version, with the texts of the reference server. */
final class Builtin extends Command {
    private final boolean version;

    private Builtin(String name, List<String> aliases, String permission, boolean version) {
        super(name, version ? "Gets the version of this server including any plugins in use" : "Gets a list of plugins running on the server", "/" + name, aliases);
        setPermission(permission);
        this.version = version;
    }

    static void register(NServer s) {
        for (String p : new String[]{"bukkit.command.plugins", "bukkit.command.version"})
            if (s.getPluginManager().getPermission(p) == null)
                s.getPluginManager().addPermission(new org.bukkit.permissions.Permission(p, org.bukkit.permissions.PermissionDefault.TRUE));
        var map = s.getCommandMap().getKnownCommands();
        for (Builtin b : List.of(new Builtin("plugins", List.of("pl"), "bukkit.command.plugins", false),
            new Builtin("version", List.of("ver", "about"), "bukkit.command.version", true))) {
            List<String> names = new ArrayList<>(b.getAliases());
            names.add(b.getName());
            for (String n : names) { map.put(n, b); map.put("bukkit:" + n, b); }
        }
    }

    @Override
    public boolean execute(CommandSender s, String label, String[] a) {
        if (!testPermission(s)) return true;
        if (!version) plugins(s);
        else if (a.length == 0) s.sendMessage(Component.text("This server is running " + Host.server.getName() + " version " + Host.server.getVersion() + " (Implementing API version " + Host.server.getBukkitVersion() + ")"));
        else describe(s, String.join(" ", a));
        return true;
    }

    /** Help of a plugin command, as the original server shows it. False: the server has its own help. */
    static boolean help(CommandSender s, String name) {
        Command c = Host.server.getCommandMap().getCommand(name.startsWith("/") ? name.substring(1) : name);
        if (c == null || c instanceof Builtin || c.getClass().getName().startsWith("org.")&& !(c instanceof org.bukkit.command.PluginCommand)) return false;
        if (!c.testPermissionSilent(s)) return false;
        String title = "Help: /" + c.getName(), y = "\u00a7e", g = "\u00a76", w = "\u00a7f";
        StringBuilder b = new StringBuilder(y + "--------- " + w + title + " " + y);
        for (int i = b.length() - 6; i < 55; i++) b.append('-');
        s.sendMessage(b.toString());
        s.sendMessage(g + "Description: " + w + (c.getDescription().isEmpty() ? "A " + ((org.bukkit.command.PluginCommand) c).getPlugin().getName() + " command" : c.getDescription()));
        s.sendMessage(g + "Usage: " + w + c.getUsage().replace("<command>", c.getName()));
        if (!c.getAliases().isEmpty()) s.sendMessage(g + "Aliases: " + w + String.join(", ", c.getAliases()));
        return true;
    }

    private static void plugins(CommandSender s) {
        List<Plugin> all = new ArrayList<>(List.of(Host.server.getPluginManager().getPlugins()));
        all.sort(java.util.Comparator.comparing(Plugin::getName, String.CASE_INSENSITIVE_ORDER));
        s.sendMessage(Component.text("ℹ ", TextColor.color(52, 159, 218)).append(Component.text("Server Plugins (%s):".formatted(all.size()), NamedTextColor.WHITE)));
        if (all.isEmpty()) return;
        s.sendMessage(Component.text("Bukkit Plugins:", TextColor.color(237, 129, 6)));
        List<Component> names = new ArrayList<>();
        for (Plugin p : all) names.add(Component.text(p.getName(), p.isEnabled() ? NamedTextColor.GREEN : NamedTextColor.RED).clickEvent(ClickEvent.runCommand("/version " + p.getName())));
        for (int i = 0; i < names.size(); i += 10)
            s.sendMessage(Component.text(" ").append(Component.text("- ", NamedTextColor.DARK_GRAY)).append(Component.join(JoinConfiguration.commas(true), names.subList(i, Math.min(i + 10, names.size())))));
    }

    private static void describe(CommandSender s, String name) {
        Plugin p = null;
        for (Plugin x : Host.server.getPluginManager().getPlugins()) {
            if (x.getName().equalsIgnoreCase(name)) { p = x; break; }
            if (p == null && x.getName().toLowerCase().contains(name.toLowerCase())) p = x;
        }
        if (p == null) {
            s.sendMessage(Component.text("This server is not running any plugin by that name."));
            s.sendMessage(Component.text("Use /plugins to get a list of plugins."));
            return;
        }
        PluginMeta m = p.getPluginMeta();
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.text(m.getName()).append(Component.text(" version ")).append(Component.text(m.getVersion(), NamedTextColor.GREEN)));
        if (m.getDescription() != null) lines.add(Component.text(m.getDescription()));
        if (m.getWebsite() != null) lines.add(Component.text("Website: ").append(Component.text(m.getWebsite(), NamedTextColor.GREEN)));
        if (!m.getAuthors().isEmpty()) lines.add(Component.text((m.getAuthors().size() == 1 ? "Author: " : "Authors: ")).append(names(m.getAuthors())));
        if (!m.getContributors().isEmpty()) lines.add(Component.text("Contributors: ").append(names(m.getContributors())));
        s.sendMessage(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), lines));
    }

    private static Component names(List<String> l) {
        var out = Component.text();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) out.append(Component.text((l.size() > 2 ? ", " : " ") + (i == l.size() - 1 ? "and " : "")));
            out.append(Component.text(l.get(i), NamedTextColor.GREEN));
        }
        return out.build();
    }

    @Override
    public List<String> tabComplete(CommandSender s, String alias, String[] a) {
        if (!version || a.length != 1) return List.of();
        List<String> out = new ArrayList<>();
        for (Plugin p : Host.server.getPluginManager().getPlugins()) if (p.getName().toLowerCase().startsWith(a[0].toLowerCase())) out.add(p.getName());
        return out;
    }
}
