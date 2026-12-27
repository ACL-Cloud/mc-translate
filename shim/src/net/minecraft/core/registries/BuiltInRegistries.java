package net.minecraft.core.registries;

import net.minecraft.core.DefaultedRegistry;
import net.minecraft.resources.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;

public final class BuiltInRegistries {
    public static final DefaultedRegistry<Block> BLOCK=new DefaultedRegistry<>(ResourceKey.createRegistryKey(Identifier.withDefaultNamespace("block")));
    public static final DefaultedRegistry<Biome> BIOME=new DefaultedRegistry<>(Registries.BIOME);
    static {
        for (var material : org.bukkit.Registry.BLOCK) {
            var key=material.getKey();
            var block=Blocks.byName(key.getKey());
            if (block!=null) BLOCK.add(Identifier.parse(key.toString()),block);
        }
        for (var biome : org.bukkit.Registry.BIOME) BIOME.add(Identifier.parse(biome.getKey().toString()),new Biome(biome.getKey().getKey()));
    }
}
