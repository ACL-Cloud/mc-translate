package org.bukkit.craftbukkit.command;

import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;

public final class VanillaCommandWrapper {
    private VanillaCommandWrapper() {}
    public static CommandSourceStack getListener(CommandSender sender) {
        return sender instanceof org.bukkit.entity.Entity e ? new org.mockbukkit.mockbukkit.command.CommandSourceStackMock(e.getLocation(), sender, e)
            : new org.mockbukkit.mockbukkit.command.CommandSourceStackMock(org.bukkit.Bukkit.getWorlds().getFirst().getSpawnLocation(), sender, null);
    }
}
