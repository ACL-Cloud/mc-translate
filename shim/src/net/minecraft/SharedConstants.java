package net.minecraft;

public final class SharedConstants {
    private static final WorldVersion VERSION = new WorldVersion() {
        @Override public String name() { return org.bukkit.Bukkit.getMinecraftVersion(); }
        @Override public String id() { return name(); }
        @Override public int protocolVersion() { return nativehost.Net.PROTOCOL; }
    };
    private SharedConstants() {}
    public static WorldVersion getCurrentVersion() { return VERSION; }
    public static int getProtocolVersion() { return VERSION.protocolVersion(); }
}
