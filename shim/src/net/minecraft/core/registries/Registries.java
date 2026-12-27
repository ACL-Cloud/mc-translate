package net.minecraft.core.registries;

import net.minecraft.core.Registry;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.Biome;

public final class Registries {
    public static final ResourceKey<Registry<Biome>> BIOME=ResourceKey.createRegistryKey(Identifier.withDefaultNamespace("worldgen/biome"));
}
