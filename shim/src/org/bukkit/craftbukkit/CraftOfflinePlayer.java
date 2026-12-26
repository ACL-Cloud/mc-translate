package org.bukkit.craftbukkit;

import net.minecraft.server.players.NameAndId;
import org.mockbukkit.mockbukkit.entity.OfflinePlayerMock;

public final class CraftOfflinePlayer extends OfflinePlayerMock {
    public CraftOfflinePlayer(CraftServer server, NameAndId who) { super(who.id(), who.name()); }
}
