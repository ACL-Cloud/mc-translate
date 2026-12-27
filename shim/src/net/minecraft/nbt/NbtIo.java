package net.minecraft.nbt;

import java.io.*;
import java.util.zip.*;
import nativehost.Nbt;

public final class NbtIo {
    public static CompoundTag readCompressed(InputStream input, NbtAccounter budget) throws IOException {
        try (var in = new GZIPInputStream(input)) {
            byte[] bytes = in.readNBytes(budget.limit() + 1);
            if (bytes.length > budget.limit()) throw new IOException("NBT too large");
            return new CompoundTag(Nbt.decode(bytes, true));
        }
    }
    public static void writeCompressed(CompoundTag root, OutputStream output) throws IOException {
        try (var out = new GZIPOutputStream(output)) { out.write(Nbt.encode(root.raw(), true)); }
    }
}
