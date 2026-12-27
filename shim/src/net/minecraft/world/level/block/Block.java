package net.minecraft.world.level.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

public record Block(nativehost.Blocks.Def definition) {
    public MapColor defaultMapColor() { return MapColor.of(definition.color); }
    public BlockState defaultBlockState() { return new BlockState(definition.normal); }
}
