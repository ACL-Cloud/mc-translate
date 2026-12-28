package net.minecraft.world.level.block.entity;

import java.io.*;
import java.util.Map;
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
            // The server keeps the data of plugins apart.
            output.tag().raw().remove("PumpkinCustomData");
            var data = NStates.data(world, x, y, z);
            if (!data.isEmpty()) output.tag().raw().put("PublicBukkitValues", data);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public void loadWithComponents(ValueInput input) {
        var tag = input.tag().copy();
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        var data = tag.raw().remove("PublicBukkitValues");
        try { Host.call("b.setnbt", world, x, y, z, Nbt.encode(tag.raw(), false)); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        NStates.data(world, x, y, z, data instanceof Map<?,?> m ? (Map<String,Object>) m : Map.of());
    }
}
