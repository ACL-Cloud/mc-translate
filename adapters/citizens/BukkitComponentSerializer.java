package clib.net.kyori.adventure.platform.bukkit;

import clib.net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

public final class BukkitComponentSerializer {
    public static LegacyComponentSerializer legacy() {
        var serializer = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
        return component -> serializer.serialize(component.value());
    }
}
