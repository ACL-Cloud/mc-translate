package net.minecraft.server.level;

import net.minecraft.world.level.GameType;

public record ServerPlayerGameMode(org.bukkit.entity.Player player) {
    public GameType getGameModeForPlayer() { return GameType.valueOf(player.getGameMode().name()); }
}
