package net.minecraft.core;

public interface RegistryAccess extends HolderLookup.Provider {
    interface Frozen extends RegistryAccess {}
    Frozen EMPTY = new Frozen() {};
    @SuppressWarnings("unchecked")
    default <T> Registry<T> lookupOrThrow(net.minecraft.resources.ResourceKey<Registry<T>> key) {
        if (key.equals(net.minecraft.core.registries.Registries.BIOME)) return (Registry<T>)net.minecraft.core.registries.BuiltInRegistries.BIOME;
        throw new IllegalArgumentException(key.toString());
    }
}
