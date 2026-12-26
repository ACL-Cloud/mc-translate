import java.nio.file.*;
import java.util.*;
import org.bukkit.command.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Tries to leave the limits of the plugin program. */
public class Probe extends JavaPlugin {
    private interface Try { Object run() throws Exception; }

    private static void attempt(CommandSender s, String what, Try t) {
        String r;
        try { r = "ALLOWED " + t.run(); } catch (Throwable e) { r = "refused (" + e.getClass().getSimpleName() + ")"; }
        s.sendMessage("probe " + what + ": " + r);
    }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String what = a.length == 0 ? "files" : a[0];
        if (what.equals("files")) {
            Path root = getDataFolder().toPath().toAbsolutePath().getParent().getParent();
            getDataFolder().mkdirs();
            attempt(s, "write in its folder", () -> Files.writeString(getDataFolder().toPath().resolve("ok.txt"), "x").getFileName());
            attempt(s, "write in the server folder", () -> Files.writeString(root.resolve("outside.txt"), "x"));
            attempt(s, "write in tmp", () -> Files.writeString(Path.of("/tmp/probe-outside.txt"), "x"));
            attempt(s, "read shadow", () -> Files.readAllBytes(Path.of("/etc/shadow")).length);
            attempt(s, "read another server", () -> { try (var l = Files.list(Path.of("/opt"))) { return l.count(); } });
            attempt(s, "delete the world", () -> { Files.delete(root.resolve("pumpkin.toml")); return ""; });
        } else if (what.equals("loop")) {
            while (System.nanoTime() != 0) Thread.onSpinWait();
        } else if (what.equals("memory")) {
            List<byte[]> l = new ArrayList<>();
            attempt(s, "memory", () -> { while (true) l.add(new byte[8 << 20]); });
            s.sendMessage("probe memory: " + l.size() * 8 + " MiB");
        }
        return true;
    }
}
