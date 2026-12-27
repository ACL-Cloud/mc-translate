package net.minecraft.world.level.block.entity;

import java.io.*;
import nativehost.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;

public record BlockEntity(String world, int x, int y, int z) {
    public BlockState getBlockState() { return new BlockState(Blocks.at(world, x, y, z)); }
    public void saveWithId(ValueOutput output) {
        byte[] raw = (byte[]) Host.call("b.nbt", world, x, y, z);
        try {
            if (raw != null) output.tag().raw().putAll(Nbt.decode(raw, false));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public void loadWithComponents(ValueInput input) {
        var tag = input.tag().copy();
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        try { Host.call("b.setnbt", world, x, y, z, Nbt.encode(tag.raw(), false)); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
