package net.minecraft.world.level;

import net.minecraft.resources.*;
import net.minecraft.core.RegistryAccess;

public abstract class Level implements CommonLevelAccessor {
    public static final ResourceKey<Level> OVERWORLD=key("overworld"), NETHER=key("the_nether"), END=key("the_end");
    private static ResourceKey<Level> key(String name) {
        return new ResourceKey<>(Identifier.withDefaultNamespace("dimension"),Identifier.parse(name));
    }
    private final org.bukkit.World world;
    protected Level(org.bukkit.World world) { this.world=world; }
    public org.bukkit.World getWorld() { return world; }
    public ResourceKey<Level> dimension() { return key(world.getKey().toString()); }
    public RegistryAccess registryAccess() { return RegistryAccess.EMPTY; }
}
