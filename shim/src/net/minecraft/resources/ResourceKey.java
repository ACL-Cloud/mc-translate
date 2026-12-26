package net.minecraft.resources;

public record ResourceKey<T>(Identifier registry, Identifier identifier) {
    public static <T> ResourceKey<net.minecraft.core.Registry<T>> createRegistryKey(Identifier name) { return new ResourceKey<>(Identifier.withDefaultNamespace("root"), name); }
}
