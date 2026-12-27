package com.comphenix.protocol.utility;

public final class NativePackages {
    private NativePackages() {}
    public static void initialize() {
        // The Bukkit server is a mock. Its Java package does not contain the CraftBukkit shims.
        MinecraftVersion.setCurrentVersion(new MinecraftVersion(26,4,1));
        MinecraftReflection.setMinecraftPackage("net.minecraft","org.bukkit.craftbukkit");
    }
}
