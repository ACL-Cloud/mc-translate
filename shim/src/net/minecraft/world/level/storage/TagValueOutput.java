package net.minecraft.world.level.storage;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;

public record TagValueOutput(CompoundTag tag) implements ValueOutput {
    public static TagValueOutput createWithContext(ProblemReporter reporter, HolderGetter.Provider provider) {
        return new TagValueOutput(new CompoundTag());
    }
    public static TagValueOutput createWithContext(ProblemReporter reporter, net.minecraft.core.HolderLookup.Provider provider) {
        return createWithContext(reporter, (HolderGetter.Provider) provider);
    }
    public CompoundTag buildResult() { return tag; }
}
