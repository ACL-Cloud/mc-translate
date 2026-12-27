package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.core.skills.placeholders.PlaceholderMeta;
import io.lumine.mythic.core.utils.jnbt.*;
import java.util.*;

public final class VolatileCompoundTag extends CompoundTag {
    public VolatileCompoundTag(Map<String,Tag> values) { super(new LinkedHashMap<>(values)); }
    static VolatileCompoundTag from(Map<String,Object> raw) {
        Map<String,Tag> out=new LinkedHashMap<>();
        raw.forEach((key,value) -> out.put(key,wrap(value)));
        return new VolatileCompoundTag(out);
    }
    @SuppressWarnings("unchecked")
    private static Tag wrap(Object value) {
        return switch (value) {
            case Map<?,?> m -> from((Map<String,Object>)m);
            case List<?> l -> {
                List<Tag> tags=l.stream().map(VolatileCompoundTag::wrap).toList();
                yield new ListTag(tags.isEmpty()?EndTag.class:tags.getFirst().getClass(),tags);
            }
            case byte[] a -> new ByteArrayTag(a);
            case int[] a -> new IntArrayTag(a);
            case long[] a -> new Tag() { public Object getValue() { return a.clone(); } };
            case Byte b -> new ByteTag(b);
            case Boolean b -> new ByteTag((byte)(b?1:0));
            case Integer i -> new IntTag(i);
            case Short s -> new ShortTag(s);
            case Float f -> new FloatTag(f);
            case Double d -> new DoubleTag(d);
            case Long l -> new LongTag(l);
            default -> new StringTag(value.toString());
        };
    }
    static Map<String,Object> raw(CompoundTag compound,PlaceholderMeta meta) {
        Map<String,Object> out=new LinkedHashMap<>();
        compound.getValue().forEach((key,value) -> out.put(key,unwrap(value,meta)));
        return out;
    }
    private static Object unwrap(Tag tag,PlaceholderMeta meta) {
        return switch (tag) {
            case CompoundTag c -> raw(c,meta);
            case ListTag list -> new ArrayList<>(list.getValue().stream().map(t -> unwrap(t,meta)).toList());
            case PlaceholderIntTag t -> meta==null?t.getValue().get():t.getValue().get(meta);
            case PlaceholderFloatTag t -> meta==null?t.getValue().get():t.getValue().get(meta);
            case PlaceholderDoubleTag t -> meta==null?t.getValue().get():t.getValue().get(meta);
            case PlaceholderStringTag t -> meta==null?t.getValue().get():t.getValue().get(meta);
            default -> tag.getValue();
        };
    }
    public net.minecraft.nbt.CompoundTag toNMSTag() { return toNMSTag(null); }
    public net.minecraft.nbt.CompoundTag toNMSTag(PlaceholderMeta meta) { return new net.minecraft.nbt.CompoundTag(raw(this,meta)); }
    public static CompoundTag fromNMSTag(net.minecraft.nbt.CompoundTag nbt) { return from(nbt.raw()); }
}
