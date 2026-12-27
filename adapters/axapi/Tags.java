package ROOT.axapi.nms.v26_4;

import ROOT.axapi.items.nbt.*;
import java.util.*;

final class Tags implements CompoundTag {
    final Map<String,Object> data = new LinkedHashMap<>();
    static Tag wrap(Object value) {
        if (value instanceof Map<?,?> map) {
            var t = new Tags();
            map.forEach((k,v) -> t.data.put(k.toString(),v instanceof Map || v instanceof List ? wrap(v) : v));
            return t;
        }
        if (value instanceof List<?> list) {
            var t = new Sequence();
            list.forEach(v -> t.add(wrap(v)));
            return t;
        }
        return () -> value;
    }
    static final class Sequence implements ListTag {
        final List<Tag> values = new ArrayList<>();
        public Object getParent() { return values; }
        public void add(Tag tag) { values.add(tag); }
        public void remove(Tag tag) { values.remove(tag); }
        public boolean contains(Tag tag) { return values.contains(tag); }
    }
    public Object getParent() { return data; }
    public void put(String key,Tag value) { data.put(key,value); }
    public Set<String> getAllKeys() { return data.keySet(); }
    public boolean contains(String key) { return data.containsKey(key); }
    public boolean isEmpty() { return data.isEmpty(); }
    public void remove(String key) { data.remove(key); }
    public void putUUID(String key,UUID id) {
        long a = id.getMostSignificantBits(), b = id.getLeastSignificantBits();
        putIntArray(key,new int[]{(int)(a>>>32),(int)a,(int)(b>>>32),(int)b});
    }
    public boolean containsUUID(String key) { return data.get(key) instanceof int[] a && a.length == 4; }
    public UUID getUUID(String key) {
        if (!containsUUID(key)) return null;
        int[] a = getIntArray(key);
        return new UUID((long)a[0]<<32 | Integer.toUnsignedLong(a[1]),(long)a[2]<<32 | Integer.toUnsignedLong(a[3]));
    }
    public CompoundTag getCompound(String key) { return data.get(key) instanceof CompoundTag t ? t : new Tags(); }
    public ListTag getList(String key) { return data.get(key) instanceof ListTag t ? t : new Sequence(); }
    public void putBoolean(String key,boolean value) { putByte(key,(byte)(value ? 1 : 0)); }
    public Boolean getBoolean(String key) { return getByte(key) != 0; }
    public void putString(String key,String value) { data.put(key,value); }
    public String getString(String key) { return data.get(key) instanceof String s ? s : ""; }
    public void putByte(String key,byte value) { data.put(key,value); }
    public Byte getByte(String key) { return data.get(key) instanceof Number n ? n.byteValue() : (byte)0; }
    public void putByteArray(String key,byte[] value) { data.put(key,value); }
    public byte[] getByteArray(String key) { return data.get(key) instanceof byte[] a ? a : new byte[0]; }
    public void putByteArray(String key,List<Byte> list) {
        byte[] a = new byte[list.size()];
        for (int i=0;i<a.length;i++) a[i] = list.get(i);
        putByteArray(key,a);
    }
    public void putShort(String key,short value) { data.put(key,value); }
    public Short getShort(String key) { return data.get(key) instanceof Number n ? n.shortValue() : (short)0; }
    public void putInt(String key,int value) { data.put(key,value); }
    public Integer getInt(String key) { return data.get(key) instanceof Number n ? n.intValue() : (int)0; }
    public void putIntArray(String key,int[] value) { data.put(key,value); }
    public int[] getIntArray(String key) { return data.get(key) instanceof int[] a ? a : new int[0]; }
    public void putIntArray(String key,List<Integer> list) {
        int[] a = new int[list.size()];
        for (int i=0;i<a.length;i++) a[i] = list.get(i);
        putIntArray(key,a);
    }
    public void putLong(String key,long value) { data.put(key,value); }
    public Long getLong(String key) { return data.get(key) instanceof Number n ? n.longValue() : (long)0; }
    public void putLongArray(String key,long[] value) { data.put(key,value); }
    public long[] getLongArray(String key) { return data.get(key) instanceof long[] a ? a : new long[0]; }
    public void putLongArray(String key,List<Long> list) {
        long[] a = new long[list.size()];
        for (int i=0;i<a.length;i++) a[i] = list.get(i);
        putLongArray(key,a);
    }
    public void putFloat(String key,float value) { data.put(key,value); }
    public Float getFloat(String key) { return data.get(key) instanceof Number n ? n.floatValue() : (float)0; }
    public void putDouble(String key,double value) { data.put(key,value); }
    public Double getDouble(String key) { return data.get(key) instanceof Number n ? n.doubleValue() : (double)0; }
}
