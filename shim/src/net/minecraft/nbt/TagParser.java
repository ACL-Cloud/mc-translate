package net.minecraft.nbt;

import org.mockbukkit.mockbukkit.inventory.data.Snbt;

public final class TagParser {
    public static CompoundTag parseCompoundFully(String text) {
        if (Tag.wrap(Snbt.parse(text)) instanceof CompoundTag c) return c.copy();
        throw new IllegalArgumentException("Expected a compound");
    }
}
