package net.minecraft.world.level.dimension;

import java.nio.file.Path;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public record DimensionType(boolean hasCeiling) {
    public static Path getStorageFolder(ResourceKey<Level> key,Path root) {
        var world=org.bukkit.Bukkit.getWorld(org.bukkit.NamespacedKey.fromString(key.identifier().toString()));
        if (world==null) throw new IllegalArgumentException(key.toString());
        return world.getWorldFolder().toPath();
    }
}
