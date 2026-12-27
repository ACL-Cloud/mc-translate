package net.minecraft.world.level.storage;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;

public record TagValueInput(CompoundTag tag) implements ValueInput {
    public static TagValueInput create(ProblemReporter reporter, HolderGetter.Provider provider, CompoundTag tag) {
        return new TagValueInput(tag);
    }
    public static TagValueInput create(ProblemReporter reporter, net.minecraft.core.HolderLookup.Provider provider, CompoundTag tag) {
        return create(reporter, (HolderGetter.Provider) provider, tag);
    }
}
