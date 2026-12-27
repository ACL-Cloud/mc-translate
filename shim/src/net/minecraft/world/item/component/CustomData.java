package net.minecraft.world.item.component;

import net.minecraft.nbt.CompoundTag;

public final class CustomData {
    private final CompoundTag tag;
    public CustomData(CompoundTag value) { tag = value.copy(); }
    public CompoundTag copyTag() { return tag.copy(); }
}
