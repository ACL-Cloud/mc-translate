package net.minecraft.world.level.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public interface LevelData {
    record RespawnData(ResourceKey<Level> dimension,BlockPos pos) {}
}
