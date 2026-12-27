package org.spigotmc;

public final class AsyncCatcher {
    public static boolean enabled = true;
    private AsyncCatcher() {}
    public static void catchOp(String reason) {
        if (enabled && !org.bukkit.Bukkit.isPrimaryThread()) throw new IllegalStateException("Asynchronous " + reason + "!");
    }
}
