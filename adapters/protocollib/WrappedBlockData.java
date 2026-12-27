package com.comphenix.protocol.wrappers;

import nativehost.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

public abstract class WrappedBlockData extends AbstractWrapper implements ClonableWrapper {
    public WrappedBlockData(Object handle) { super(BlockState.class); setHandle(handle); }
    public abstract Material getType();
    public abstract int getData();
    public abstract void setType(Material type);
    public abstract void setData(int data);
    public abstract void setTypeAndData(Material type,int data);
    public abstract WrappedBlockData deepClone();
    public static WrappedBlockData createData(Material type) { return createData(type.createBlockData()); }
    public static WrappedBlockData createData(Material type,int data) {
        WrappedBlockData value=createData(type); if (data!=0) value.setData(data); return value;
    }
    public static WrappedBlockData fromHandle(Object o) { return new State(o); }
    public static WrappedBlockData createData(Object o) {
        if (o instanceof Material m) return createData(m);
        return fromHandle(o instanceof BlockData data ? new BlockState(Blocks.id(data.getAsString())) : o);
    }
    private static class State extends WrappedBlockData {
        State(Object o) { super(o); }
        private int id() { return ((BlockState)handle).id(); }
        public Material getType() { return Material.matchMaterial(Blocks.of(id()).name); }
        public int getData() { return id()-Blocks.of(id()).first; }
        public void setType(Material m) { setHandle(createData(m).getHandle()); }
        public void setData(int n) { setTypeAndData(getType(),n); }
        public void setTypeAndData(Material m,int n) {
            var def=Blocks.of(m.getKey().getKey());
            if (n<0 || n>=def.count) throw new IllegalArgumentException("Invalid state");
            setHandle(new BlockState(def.first+n));
        }
        public WrappedBlockData deepClone() { return new State(handle); }
    }
    public int hashCode() { return handle.hashCode(); }
    public boolean equals(Object o) { return super.equals(o); }
    public String toString() { return handle.toString(); }
}
