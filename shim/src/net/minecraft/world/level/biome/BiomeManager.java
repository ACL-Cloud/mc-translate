package net.minecraft.world.level.biome;

import net.minecraft.core.*;

public record BiomeManager(NoiseBiomeSource source) {
    public interface NoiseBiomeSource { Holder<Biome> getNoiseBiome(int x,int y,int z); }
    public BiomeManager withDifferentSource(NoiseBiomeSource other) { return new BiomeManager(other); }
    public Holder<Biome> getBiome(BlockPos p) { return source.getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2); }
}
