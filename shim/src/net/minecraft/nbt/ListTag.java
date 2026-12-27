package net.minecraft.nbt;

import java.util.*;

public final class ListTag extends Tag.Scalar {
    private final List<Object> data;
    public ListTag() { this(new ArrayList<>()); }
    ListTag(List<Object> data) { super(data); this.data = data; }
    public int size() { return data.size(); }
    public Tag get(int i) { return Tag.wrap(data.get(i)); }
    public String getString(int i) { return data.get(i) instanceof String s ? s : ""; }
    public CompoundTag getCompound(int i) { return get(i) instanceof CompoundTag c ? c : null; }
    public Tag remove(int i) { return Tag.wrap(data.remove(i)); }
    public boolean setTag(int i, Tag v) { data.set(i, v.raw()); return true; }
    public boolean addTag(int i, Tag v) { data.add(i, v.raw()); return true; }
}
