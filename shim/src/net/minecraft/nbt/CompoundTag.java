package net.minecraft.nbt;

import java.util.*;
import nativehost.Nbt;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;

public final class CompoundTag extends Tag.Scalar {
    private final Map<String,Object> data;
    public CompoundTag() { this(new LinkedHashMap<>()); }
    public CompoundTag(Map<String,Object> data) { super(data); this.data = data; }
    @Override public Map<String,Object> raw() { return data; }
    public CompoundTag copy() { return new CompoundTag(Nbt.compound(Nbt.bytes(data))); }
    public Set<String> keySet() { return data.keySet(); }
    public boolean contains(String k) { return data.containsKey(k); }
    public void remove(String k) { data.remove(k); }
    public Tag put(String k, Tag v) { return Tag.wrap(data.put(k, v.raw())); }
    public Tag get(String k) { return Tag.wrap(data.get(k)); }
    public CompoundTag getCompound(String k) { return get(k) instanceof CompoundTag c ? c : null; }
    public ListTag getList(String k) { return get(k) instanceof ListTag l ? l : null; }
    public CompoundTag merge(CompoundTag other) {
        mergeInto(other.copy());
        return this;
    }
    private void mergeInto(CompoundTag other) {
        other.data.forEach((k,v) -> {
            if (v instanceof Map && get(k) instanceof CompoundTag c) c.mergeInto(other.getCompound(k));
            else data.put(k, v);
        });
    }
    private Number number(String k) { return data.get(k) instanceof Number n ? n : 0; }
    public void putBoolean(String k, boolean v) { putByte(k, (byte) (v ? 1 : 0)); }
    public boolean getBoolean(String k) { return getByte(k) != 0; }
    @Override public String toString() {
        var out = new StringJoiner(",", "{", "}");
        data.forEach((k,v) -> out.add((k.matches("[a-zA-Z0-9._+-]+") ? k : Snbt.format(k)) + ":" + Tag.wrap(v)));
        return out.toString();
    }
    public void putByte(String k, byte v) { data.put(k, v); }
    public byte getByte(String k) { return number(k).byteValue(); }
    public void putShort(String k, short v) { data.put(k, v); }
    public short getShort(String k) { return number(k).shortValue(); }
    public void putInt(String k, int v) { data.put(k, v); }
    public int getInt(String k) { return number(k).intValue(); }
    public void putLong(String k, long v) { data.put(k, v); }
    public long getLong(String k) { return number(k).longValue(); }
    public void putFloat(String k, float v) { data.put(k, v); }
    public float getFloat(String k) { return number(k).floatValue(); }
    public void putDouble(String k, double v) { data.put(k, v); }
    public double getDouble(String k) { return number(k).doubleValue(); }
    public void putString(String k, String v) { data.put(k, v); }
    public String getString(String k) { return data.get(k) instanceof String v ? v : ""; }
    public void putByteArray(String k, byte[] v) { data.put(k, v); }
    public byte[] getByteArray(String k) { return data.get(k) instanceof byte[] v ? v : new byte[0]; }
    public void putIntArray(String k, int[] v) { data.put(k, v); }
    public int[] getIntArray(String k) { return data.get(k) instanceof int[] v ? v : new int[0]; }
    public void putLongArray(String k, long[] v) { data.put(k, v); }
    public long[] getLongArray(String k) { return data.get(k) instanceof long[] v ? v : new long[0]; }
}
