package de.oliver.fancysitula.versions.v26_4.utils;

import nativehost.NPlayer;
import org.bukkit.entity.Player;
import net.minecraft.server.level.ServerPlayer;

public final class VanillaPlayerAdapter {
    public static ServerPlayer asVanilla(Player player) { return NPlayer.handle((NPlayer)player); }
}
