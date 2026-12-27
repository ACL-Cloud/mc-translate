package net.minecraft.core;

import com.mojang.serialization.DynamicOps;

public interface HolderLookup {
    interface Provider extends HolderGetter.Provider {
        default <T> DynamicOps<T> createSerializationContext(DynamicOps<T> ops) { return ops; }
    }
}
