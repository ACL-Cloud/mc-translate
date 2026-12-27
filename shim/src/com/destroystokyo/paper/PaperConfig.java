package com.destroystokyo.paper;

/** Plugins look for this class to know that the server offers the Paper API. */
public final class PaperConfig {
    private PaperConfig() {}
    public static boolean isProxyOnlineMode() { return org.bukkit.Bukkit.getOnlineMode() || org.spigotmc.SpigotConfig.bungee; }
}
