package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.wrappers.WrappedDataWatcher.Serializer;
import java.util.Optional;

public class WrappedDataValue extends AbstractWrapper {
    private static class Value {
        int index;
        Serializer serializer;
        Object data;
    }
    public WrappedDataValue(Object o) { super(Value.class); setHandle(o); }
    public WrappedDataValue(int i,Serializer s,Object v) { this(new Value()); setIndex(i); setSerializer(s); setValue(v); }
    public static WrappedDataValue fromWrappedValue(int i,Serializer s,Object v) { return new WrappedDataValue(i,s,v); }
    public int getIndex() { return ((Value)handle).index; }
    public void setIndex(int i) { ((Value)handle).index=i; }
    public Serializer getSerializer() { return ((Value)handle).serializer; }
    public void setSerializer(Serializer s) { ((Value)handle).serializer=s; }
    public Object getValue() { return ((Value)handle).data; }
    public void setValue(Object value) { ((Value)handle).data=wrap(value); }
    public Object getRawValue() { return unwrap(getValue()); }
    public void setRawValue(Object value) { setValue(value); }
    private static Object wrap(Object value) {
        if (value instanceof Optional<?> o) return o.map(WrappedDataValue::wrap);
        if (value instanceof net.minecraft.network.chat.Component || value instanceof net.kyori.adventure.text.Component) return WrappedChatComponent.fromHandle(value);
        if (value instanceof net.minecraft.core.BlockPos pos) return new BlockPosition(pos.getX(),pos.getY(),pos.getZ());
        if (value instanceof net.minecraft.world.item.ItemStack item) return item.bukkit();
        if (value instanceof net.minecraft.world.level.block.state.BlockState) return WrappedBlockData.fromHandle(value);
        return value;
    }
    private static Object unwrap(Object value) {
        if (value instanceof Optional<?> o) return o.map(WrappedDataValue::unwrap);
        if (value instanceof BlockPosition pos) return new net.minecraft.core.BlockPos(pos.getX(),pos.getY(),pos.getZ());
        if (value instanceof AbstractWrapper w) return w.getHandle();
        if (value instanceof org.bukkit.inventory.ItemStack item) return new net.minecraft.world.item.ItemStack(item);
        return value;
    }
}
