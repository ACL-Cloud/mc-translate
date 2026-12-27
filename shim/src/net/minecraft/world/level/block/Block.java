package net.minecraft.world.level.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

public class Block {
    private final nativehost.Blocks.Def definition;
    public Block(nativehost.Blocks.Def definition) { this.definition = definition; }
    public MapColor defaultMapColor() { return MapColor.of(definition.color); }
    public BlockState defaultBlockState() { return new BlockState(definition.normal); }
    public static BlockState stateById(int id) { return new BlockState(id); }
    public static int getId(BlockState state) { return state.id(); }
}
