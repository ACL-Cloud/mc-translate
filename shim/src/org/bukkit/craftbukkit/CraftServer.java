package org.bukkit.craftbukkit;

import java.util.List;
import nativehost.NServer;
import org.bukkit.command.SimpleCommandMap;

/** Name plugins look for by reflection. Our own class: nothing comes from the original server. */
public final class CraftServer extends NServer {
    public CraftServer(List<Object> d) { super(d); }
    @Override public org.mockbukkit.mockbukkit.command.CommandMapMock getCommandMap() { return super.getCommandMap(); }
    /** Shows commands registered while the server runs. */
    public void syncCommands() { nativehost.Main.commandsChanged(); }
}
