package com.shanebeestudios.skbee.api.fastboard.base.adventure;

import com.shanebeestudios.skbee.api.fastboard.base.FastBoardBase;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

public class FastBoard extends FastBoardBase<Component> {
    public FastBoard(Player player) { super(player); }
    @Override protected Component text(Component value) { return value == null ? Component.empty() : value; }
    @Override protected Component emptyLine() { return Component.empty(); }
}
