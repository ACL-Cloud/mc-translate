package net.minecraft.nbt;

public enum TagType {
    END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY;
    public String getName() { return name().replace("_ARRAY", "[]"); }
}
