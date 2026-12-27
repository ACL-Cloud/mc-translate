package com.shanebeestudios.skbee.api.fastboard.base;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;

public class FastBoard extends FastBoardBase<String> {
    public FastBoard(Player player) { super(player); }
    @Override protected Component text(String value) { return value == null ? Component.empty() : LegacyComponentSerializer.legacySection().deserialize(value); }
    @Override protected String emptyLine() { return ""; }
}
