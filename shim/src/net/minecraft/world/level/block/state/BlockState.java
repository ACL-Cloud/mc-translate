package net.minecraft.world.level.block.state;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.*;

public record BlockState(int id) {
    private nativehost.Blocks.Def def() { return nativehost.Blocks.of(id); }
    public Block getBlock() { return Blocks.byName(def().name); }
    public boolean isAir() { return def().air(); }
    public MapColor getMapColor(BlockGetter world,BlockPos pos) { return getBlock().defaultMapColor(); }
    public Comparable<?> getValue(Property<?> key) { return Integer.valueOf(def().values(id).get(key.name)); }
    public FluidState getFluidState() {
        var d=def();
        return new FluidState(switch (d.name) {
            case "water" -> id==d.normal ? Fluids.WATER : Fluids.FLOWING_WATER;
            case "lava" -> id==d.normal ? Fluids.LAVA : Fluids.FLOWING_LAVA;
            case "bubble_column","kelp","kelp_plant","seagrass","tall_seagrass" -> Fluids.WATER;
            default -> d.props.containsKey("waterlogged") && "true".equals(d.values(id).get("waterlogged")) ? Fluids.WATER : Fluids.EMPTY;
        });
    }
}
