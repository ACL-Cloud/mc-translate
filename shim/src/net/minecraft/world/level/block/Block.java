package net.minecraft.world.level.block;

import nativehost.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public record Block(Blocks.Def definition) {
    public BlockState defaultBlockState() { return new BlockState(definition.normal); }
    public static BlockState stateById(int id) { return new BlockState(id); }
    public static int getId(BlockState state) { return state.id(); }
}
