package net.minecraft.server.level;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import nativehost.Blocks;

public class ServerLevel extends net.minecraft.world.level.Level {
    public ServerLevel(org.bukkit.World world) { super(world); }
    public BlockEntity getBlockEntity(BlockPos pos) {
        var block = new BlockEntity(getWorld().getName(), pos.getX(), pos.getY(), pos.getZ());
        return Blocks.of(block.getBlockState().id()).entity() ? block : null;
    }
}
