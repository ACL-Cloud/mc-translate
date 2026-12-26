import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class Tiny extends JavaPlugin {
    @Override public void onEnable() {
        saveDefaultConfig();
        getLogger().info("Tiny is on");
    }
    @Override public void onDisable() { getLogger().info("Tiny is off"); }
    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length > 1) return false;
        String who = a.length == 1 ? a[0] : s.getName();
        s.sendMessage(ChatColor.translateAlternateColorCodes('&', getConfig().getString("message").replace("%name%", who)));
        return true;
    }
}
