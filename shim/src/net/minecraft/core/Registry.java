package net.minecraft.core;

import net.minecraft.resources.*;

public interface Registry<T> extends Iterable<T> {
    int getId(T value);
    default boolean containsKey(Identifier id) { return getValue(id)!=null; }
    T getValue(Identifier id);
    ResourceKey<Registry<T>> key();
}
