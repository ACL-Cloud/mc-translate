package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.nbt.*;
import java.io.*;
import java.util.*;
import nativehost.Nbt;

@SuppressWarnings({"unchecked","rawtypes"})
final class Tags {
    private Tags() {}
    static NbtBase<?> transfer(Wire w,NbtBase<?> tag) {
        try {
            if (w.read) {
                byte[] bytes=w.tail(null);
                if (bytes.length==1 && bytes[0]==0) return null;
                return wrap("",Nbt.decode(bytes,false));
            }
            if (tag==null) w.u(0);
            else w.b.writeBytes(Nbt.encode((Map<String,Object>)raw(tag),false));
            return tag;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static Object raw(NbtBase<?> tag) {
        if (tag instanceof NbtCompound compound) {
            var out=new LinkedHashMap<String,Object>();
            compound.getValue().forEach((key,value)->out.put(key,raw(value)));
            return out;
        }
        if (tag instanceof NbtList<?> list) {
            if (list instanceof Sequence<?> s && s.size()==0 && s.empty!=null) return s.empty;
            return list.getValue().stream().map(Tags::raw).toList();
        }
        return tag.getValue();
    }
    private static NbtBase<?> wrap(String name,Object value) {
        if (value instanceof NbtBase<?> tag) { tag.setName(name); return tag; }
        if (value instanceof Map<?,?> map) {
            Compound c=new Compound(name);
            map.forEach((key,v)->c.putObject((String)key,v)); return c;
        }
        if (value instanceof Collection<?> values) {
            Sequence<?> sequence=new Sequence<>(name);
            if (values.isEmpty() && values instanceof Nbt.Items list) sequence.empty=list;
            values.forEach(sequence::addClosest); return sequence;
        }
        if (value instanceof byte[] bytes) value=bytes.clone();
        if (value instanceof int[] ints) value=ints.clone();
        if (value instanceof long[] longs) value=longs.clone();
        return new Tag<>(name,value);
    }
    private static class Tag<T> implements NbtBase<T> {
        private String name;
        T value;
        Tag(String name,T value) { this.name=name; this.value=value; }
        public NbtType getType() { return NbtType.getTypeFromID(Nbt.tag(value)); }
        public String getName() { return name; }
        public void setName(String name) { this.name=name; }
        public T getValue() { return value; }
        public void setValue(T value) { this.value=value; }
        public Object getHandle() { return raw(this); }
        public NbtBase<T> deepClone() { return (NbtBase<T>)wrap(name,raw(this)); }
        public boolean accept(NbtVisitor v) { return v.visit(this); }
        public String toString() { return value.toString(); }
    }
    private static class Sequence<T> extends Tag<List<NbtBase<T>>> implements NbtList<T> {
        private NbtType type=NbtType.TAG_END;
        private List<?> empty;
        Sequence(String name) { super(name,new ArrayList<>()); }
        public NbtType getElementType() { return type; }
        public void setElementType(NbtType t) { type=t; empty=null; }
        public void addClosest(Object v) { add((NbtBase<T>)wrap("",v)); }
        public void addClosest(Object v,NbtType t) { setElementType(t); addClosest(v); }
        public void add(NbtBase<T> tag) {
            if (type==NbtType.TAG_END) type=tag.getType();
            if (tag.getType()!=type) throw new IllegalArgumentException("Mixed list");
            value.add(tag);
        }
        public void add(String v) { addClosest(v); }
        public void add(byte v) { addClosest(v); }
        public void add(short v) { addClosest(v); }
        public void add(int v) { addClosest(v); }
        public void add(long v) { addClosest(v); }
        public void add(double v) { addClosest(v); }
        public void add(byte[] v) { addClosest(v); }
        public void add(int[] v) { addClosest(v); }
        public void remove(Object o) { value.removeIf(t->t==o || Objects.deepEquals(t.getValue(),o)); }
        public T getValue(int i) { return value.get(i).getValue(); }
        public int size() { return value.size(); }
        public Collection<NbtBase<T>> asCollection() { return value; }
        public Iterator<T> iterator() { return value.stream().map(NbtBase::getValue).iterator(); }
        public boolean accept(NbtVisitor v) {
            if (v.visitEnter(this)) for (var t:value) if (!t.accept(v)) break;
            return v.visitLeave(this);
        }
    }
    private static class Compound extends Tag<Map<String,NbtBase<?>>> implements NbtCompound {
        Compound(String name) { super(name,new LinkedHashMap<>()); }
        public boolean containsKey(String key) { return value.containsKey(key); }
        public Set<String> getKeys() { return value.keySet(); }
        public <T> NbtBase<T> getValue(String key) { return (NbtBase<T>)value.get(key); }
        public NbtBase<?> getValueOrDefault(String key,NbtType type) {
            return value.computeIfAbsent(key,k->wrap(k,switch(type) {
                case TAG_BYTE -> (byte)0;
                case TAG_SHORT -> (short)0;
                case TAG_INT -> 0;
                case TAG_LONG -> 0L;
                case TAG_FLOAT -> 0f;
                case TAG_DOUBLE -> 0d;
                case TAG_STRING -> "";
                case TAG_LIST -> List.of();
                case TAG_COMPOUND -> Map.of();
                case TAG_BYTE_ARRAY -> new byte[0];
                case TAG_INT_ARRAY -> new int[0];
                case TAG_LONG_ARRAY -> new long[0];
                default -> throw new IllegalArgumentException("Invalid tag");
            }));
        }
        public <T> NbtCompound put(NbtBase<T> tag) { return put(tag.getName(),tag); }
        public NbtCompound put(String key,NbtBase<?> v) { return putObject(key,v); }
        public String getString(String key) { return (String)getObject(key); }
        public String getStringOrDefault(String key) { return containsKey(key) ? getString(key) : ""; }
        public NbtCompound put(String key,String v) { return putObject(key,v); }
        public byte getByte(String key) { return (byte)getObject(key); }
        public byte getByteOrDefault(String key) { return containsKey(key) ? getByte(key) : 0; }
        public NbtCompound put(String key,byte v) { return putObject(key,v); }
        public Short getShort(String key) { return (Short)getObject(key); }
        public short getShortOrDefault(String key) { return containsKey(key) ? getShort(key) : 0; }
        public NbtCompound put(String key,short v) { return putObject(key,v); }
        public int getInteger(String key) { return (int)getObject(key); }
        public int getIntegerOrDefault(String key) { return containsKey(key) ? getInteger(key) : 0; }
        public NbtCompound put(String key,int v) { return putObject(key,v); }
        public long getLong(String key) { return (long)getObject(key); }
        public long getLongOrDefault(String key) { return containsKey(key) ? getLong(key) : 0; }
        public NbtCompound put(String key,long v) { return putObject(key,v); }
        public float getFloat(String key) { return (float)getObject(key); }
        public float getFloatOrDefault(String key) { return containsKey(key) ? getFloat(key) : 0; }
        public NbtCompound put(String key,float v) { return putObject(key,v); }
        public double getDouble(String key) { return (double)getObject(key); }
        public double getDoubleOrDefault(String key) { return containsKey(key) ? getDouble(key) : 0; }
        public NbtCompound put(String key,double v) { return putObject(key,v); }
        public byte[] getByteArray(String key) { return (byte[])getObject(key); }
        public NbtCompound put(String key,byte[] v) { return putObject(key,v); }
        public int[] getIntegerArray(String key) { return (int[])getObject(key); }
        public NbtCompound put(String key,int[] v) { return putObject(key,v); }
        public NbtCompound putObject(String key,Object v) {
            if (v==null) value.remove(key); else value.put(key,wrap(key,v)); return this;
        }
        public Object getObject(String key) { return containsKey(key) ? value.get(key).getValue() : null; }
        public NbtCompound getCompound(String key) { return (NbtCompound)value.get(key); }
        public NbtCompound getCompoundOrDefault(String key) { return (NbtCompound)getValueOrDefault(key,NbtType.TAG_COMPOUND); }
        public NbtCompound put(NbtCompound v) { return put(v.getName(),v); }
        public <T> NbtList<T> getList(String key) { return (NbtList<T>)value.get(key); }
        public <T> NbtList<T> getListOrDefault(String key) { return (NbtList<T>)getValueOrDefault(key,NbtType.TAG_LIST); }
        public <T> NbtCompound put(NbtList<T> v) { return put(v.getName(),v); }
        public <T> NbtCompound put(String key,Collection<? extends NbtBase<T>> values) { return putObject(key,values); }
        public <T> NbtBase<?> remove(String key) { return value.remove(key); }
        public Iterator<NbtBase<?>> iterator() { return value.values().iterator(); }
        public boolean accept(NbtVisitor v) {
            if (v.visitEnter(this)) for (var t:this) if (!t.accept(v)) break;
            return v.visitLeave(this);
        }
    }
}
