package xyz.jpenilla.squaremap.common.chunksnapshot;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class EmptySectionHolder {
    public static final BlockState AIR=Blocks.AIR.defaultBlockState();
    public static volatile Holder<Biome> defaultBiome;
    public static void init(PalettedContainerFactory factory) { defaultBiome=factory.defaultBiome(); }
    private EmptySectionHolder() {}
}
