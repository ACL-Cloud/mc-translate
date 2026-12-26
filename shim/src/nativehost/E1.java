package nativehost;
import java.io.File;
import org.bukkit.Bukkit;
import org.mockbukkit.mockbukkit.*;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
/** Feasibility: load one plugin on the in-memory API and run commands. */
public final class E1 {
    public static void main(String[] a) throws Exception {
        long t = System.nanoTime();
        ServerMock s = MockBukkit.mock();
        s.addSimpleWorld("world");
        System.out.println("api ms " + (System.nanoTime() - t) / 1000000);
        PlayerMock p = s.addPlayer("alice"), q = s.addPlayer("bob");
        p.setOp(true); q.setOp(true);
        var u = new PluginLoading.Unit(s, new File(a[0]), new File(a[1]));
        var pl = u.create();
        s.getPluginManager().registerLoadedPlugin(pl);
        s.getPluginManager().enablePlugin(pl);
        System.out.println("enabled " + pl + " ms " + (System.nanoTime() - t) / 1000000);
        for (int i = 2; i < a.length; i++) {
            PlayerMock w = a[i].startsWith("bob:") ? q : p; String c = a[i].substring(a[i].indexOf(':') + 1);
            System.out.println("> " + w.getName() + " /" + c + " = " + s.dispatchCommand(w, c));
            for (int k = 0; k < 100; k++) s.getScheduler().performOneTick();
            for (PlayerMock x : new PlayerMock[]{p, q}) for (String m; (m = x.nextMessage()) != null;) System.out.println("  " + x.getName() + " < " + m);
        }
        System.out.println(java.nio.file.Files.readAllLines(java.nio.file.Path.of("/proc/self/status")).stream().filter(l -> l.startsWith("VmRSS")||l.startsWith("RssAnon")).toList());
        System.exit(0);
    }
}
