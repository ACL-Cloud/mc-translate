package net.minecraft.nbt;

import java.util.*;
import nativehost.Nbt;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;

public interface Tag {
    Object raw();
    default TagType getType() { return TagType.values()[Nbt.tag(raw())]; }

    @SuppressWarnings("unchecked")
    static Tag wrap(Object value) {
        return switch (value) {
            case null -> null;
            case Map<?,?> m -> new CompoundTag((Map<String,Object>) m);
            case List<?> l -> new ListTag((List<Object>) l);
            case String s -> new StringTag(s);
            case Integer i -> new IntTag(i);
            case Float f -> new FloatTag(f);
            case Double d -> new DoubleTag(d);
            case Long l -> new LongTag(l);
            case int[] a -> new IntArrayTag(a);
            default -> new Scalar(value);
        };
    }

    class Scalar implements Tag {
        private final Object value;
        Scalar(Object value) { this.value = value; }
        public Object raw() { return value; }
        @Override public String toString() { return Snbt.format(value); }
        @Override public boolean equals(Object other) { return other instanceof Tag t && Nbt.equal(value, t.raw()); }
        @Override public int hashCode() { return Nbt.hash(value); }
    }
}
