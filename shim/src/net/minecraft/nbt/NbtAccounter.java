package net.minecraft.nbt;

public record NbtAccounter(int limit) {
    // Bound plugin input even when the caller requests an unlimited reader.
    public static NbtAccounter unlimitedHeap() { return new NbtAccounter(64 << 20); }
}
