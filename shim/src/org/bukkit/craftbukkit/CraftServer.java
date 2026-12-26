package org.bukkit.craftbukkit;

import java.util.List;
import nativehost.NServer;
import org.bukkit.command.SimpleCommandMap;

/** Name plugins look for by reflection. Our own class: nothing comes from the original server. */
public final class CraftServer extends NServer {
    // Read by plugins that register commands by themselves.
    private final SimpleCommandMap commandMap = super.getCommandMap();

    public CraftServer(List<Object> d) { super(d); }
    public net.minecraft.server.dedicated.DedicatedServer getServer() { return (net.minecraft.server.dedicated.DedicatedServer) net.minecraft.server.MinecraftServer.getServer(); }
    @Override public org.mockbukkit.mockbukkit.command.CommandMapMock getCommandMap() { return super.getCommandMap(); }
    /** Shows commands registered while the server runs. */
    public void syncCommands() { nativehost.Main.commandsChanged(); }
}
