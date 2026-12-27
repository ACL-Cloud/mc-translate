package net.minecraft.world.level.chunk;

public final class PalettedContainerFactory {
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> defaultBiome() {
        return net.minecraft.world.level.biome.Biome.of(org.bukkit.block.Biome.PLAINS);
    }
}
