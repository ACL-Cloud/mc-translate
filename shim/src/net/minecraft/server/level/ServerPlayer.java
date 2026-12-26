package net.minecraft.server.level;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;

public class ServerPlayer extends Player {
    public ServerGamePacketListenerImpl connection;
    public ServerPlayer(org.bukkit.entity.Player bukkit, Connection c) {
        super(bukkit);
        connection = new ServerGamePacketListenerImpl(c, this);
    }
}
