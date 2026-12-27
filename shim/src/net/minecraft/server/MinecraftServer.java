package net.minecraft.server;

import net.minecraft.server.network.ServerConnectionListener;

/** Entry point of plugins that look for the connections of the server. */
public class MinecraftServer {
    private static final MinecraftServer SERVER = new net.minecraft.server.dedicated.DedicatedServer();
    /** Same length as the ticks of the server: plugins read it to know how busy it is. */
    public final double[] recentTps = {20, 20, 20};
    private final ServerConnectionListener connection = new ServerConnectionListener(this);
    public static int currentTick;

    public static MinecraftServer getServer() { return SERVER; }
    public ServerConnectionListener getConnection() { return connection; }
    public net.minecraft.core.RegistryAccess.Frozen registryAccess() { return net.minecraft.core.RegistryAccess.EMPTY; }
    public boolean isDebugging() { return false; }
    public net.minecraft.world.level.storage.LevelData.RespawnData getRespawnData() {
        var world=(org.bukkit.craftbukkit.CraftWorld)org.bukkit.Bukkit.getWorlds().getFirst();
        var p=world.getSpawnLocation();
        return new net.minecraft.world.level.storage.LevelData.RespawnData(world.getHandle().dimension(),
            new net.minecraft.core.BlockPos(p.getBlockX(),p.getBlockY(),p.getBlockZ()));
    }
    public java.nio.file.Path getWorldPath(net.minecraft.world.level.storage.LevelResource resource) {
        return org.bukkit.Bukkit.getWorlds().getFirst().getWorldFolder().toPath();
    }
}
