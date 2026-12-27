package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.wrappers.nbt.NbtCompound;
import java.lang.reflect.Type;
import java.util.*;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

@SuppressWarnings("unchecked")
public class WrappedDataWatcher implements IDataWatcher {
    private final Map<Integer,WrappedWatchableObject> values=new LinkedHashMap<>();
    private Entity entity;
    public WrappedDataWatcher() {}
    public WrappedDataWatcher(Object handle) {
        if (handle instanceof WrappedDataWatcher watcher) { entity=watcher.entity; values.putAll(watcher.values); }
        else if (handle instanceof Iterable<?> list) for (Object o:list) {
            WrappedWatchableObject value=(WrappedWatchableObject)o; values.put(value.getIndex(),value);
        } else throw new IllegalArgumentException("Invalid watcher");
    }
    public WrappedDataWatcher(Entity entity) {
        this.entity=entity;
        int flags=(entity.getFireTicks()>0?1:0)|(entity instanceof org.bukkit.entity.Player p && p.isSneaking()?2:0)|(entity instanceof org.bukkit.entity.LivingEntity l && l.isSwimming()?16:0)|(entity.isGlowing()?64:0);
        setByte(0,(byte)flags,false);
        setOptionalChatComponent(2,Optional.ofNullable(entity.customName()).map(WrappedChatComponent::fromHandle),false);
        setBoolean(3,entity.isCustomNameVisible(),false); setBoolean(4,entity.isSilent(),false);
        setBoolean(5,!entity.hasGravity(),false);
    }
    public WrappedDataWatcher(List<WrappedWatchableObject> objects) { this((Object)objects); }
    public Map<Integer,WrappedWatchableObject> asMap() { return values; }
    public Set<Integer> getIndexes() { return values.keySet(); }
    public Set<Integer> indexSet() { return getIndexes(); }
    public List<WrappedWatchableObject> getWatchableObjects() { return new ArrayList<>(values.values()); }
    public Iterator<WrappedWatchableObject> iterator() { return values.values().iterator(); }
    public int size() { return values.size(); }
    public WrappedWatchableObject getWatchableObject(int index) { return values.get(index); }
    public WrappedWatchableObject removeObject(int index) { return remove(index); }
    public WrappedWatchableObject remove(int index) { return values.remove(index); }
    public boolean hasIndex(int index) { return values.containsKey(index); }
    public void clear() { values.clear(); }
    public Object getObject(int index) { return hasIndex(index) ? values.get(index).getValue() : null; }
    public Object getObject(WrappedDataWatcherObject key) { return getObject(key.getIndex()); }
    public void setObject(int i,Object v,boolean update) {
        Serializer s=hasIndex(i) ? values.get(i).getWatcherObject().getSerializer() : Registry.get(v.getClass());
        setObject(i,s,v,update);
    }
    public void setObject(int i,Object v) { setObject(i,v,false); }
    public void setObject(int i,Serializer s,Object v,boolean update) { setObject(new WrappedDataWatcherObject(i,s),v,update); }
    public void setObject(int i,Serializer s,Object v) { setObject(i,s,v,false); }
    public void setObject(int i,WrappedWatchableObject v,boolean update) { setObject(i,v.getWatcherObject().getSerializer(),v.getValue(),update); }
    public void setObject(int i,WrappedWatchableObject v) { setObject(i,v,false); }
    public void setObject(WrappedDataWatcherObject k,WrappedWatchableObject v,boolean update) { setObject(k,v.getValue(),update); }
    public void setObject(WrappedDataWatcherObject k,WrappedWatchableObject v) { setObject(k,v,false); }
    public void setObject(WrappedDataWatcherObject k,Object v,boolean update) {
        WrappedWatchableObject o=new WrappedWatchableObject(k,v);
        o.setDirtyState(update); values.put(k.getIndex(),o);
    }
    public void setObject(WrappedDataWatcherObject k,Object v) { setObject(k,v,false); }
    public WrappedDataWatcher deepClone() {
        WrappedDataWatcher copy=new WrappedDataWatcher(); copy.entity=entity;
        for (var o:this) {
            Object value=o.getValue();
            if (value instanceof ItemStack item) value=item.clone();
            else if (value instanceof ClonableWrapper c) value=c.deepClone();
            copy.setObject(o.getWatcherObject(),value,o.getDirtyState());
        }
        return copy;
    }
    public Object getHandle() { return this; }
    public static WrappedDataWatcher getEntityWatcher(Entity e) { return new WrappedDataWatcher(e); }
    public Entity getEntity() { return entity; }
    public void setEntity(Entity e) { entity=e; }
    public List<WrappedDataValue> toDataValueCollection() {
        List<WrappedDataValue> out=new ArrayList<>();
        for (var o:this) out.add(new WrappedDataValue(o.getIndex(),o.getWatcherObject().getSerializer(),o.getValue()));
        return out;
    }
    public static Integer getTypeID(Class<?> type) { return (Integer)Registry.get(type).getHandle(); }
    public static Class<?> getTypeClass(int id) { return Registry.byId(id).getType(); }
    public boolean equals(Object obj) { return obj instanceof WrappedDataWatcher w && values.equals(w.values); }
    public int hashCode() { return values.hashCode(); }
    public String toString() { return values.toString(); }
    public Short getShort(int index) { return (Short)getObject(index); }
    public NbtCompound getNBTCompound(int index) { return (NbtCompound)getObject(index); }
    public void setNBTCompound(int index,NbtCompound v,boolean update) { setObject(index,Registry.getNBTCompoundSerializer(),v,update); }
    public Byte getByte(int index) { return (Byte)getObject(index); }
    public void setByte(int index,byte value,boolean update) { setObject(index,Registry.byId(0),value,update); }
    public Integer getInteger(int index) { return (Integer)getObject(index); }
    public void setInteger(int index,Integer value,boolean update) { setObject(index,Registry.byId(1),value,update); }
    public Long getLong(int index) { return (Long)getObject(index); }
    public void setLong(int index,Long value,boolean update) { setObject(index,Registry.byId(2),value,update); }
    public Float getFloat(int index) { return (Float)getObject(index); }
    public void setFloat(int index,Float value,boolean update) { setObject(index,Registry.byId(3),value,update); }
    public String getString(int index) { return (String)getObject(index); }
    public void setString(int index,String value,boolean update) { setObject(index,Registry.byId(4),value,update); }
    public WrappedChatComponent getChatComponent(int index) { return (WrappedChatComponent)getObject(index); }
    public void setChatComponent(int index,WrappedChatComponent value,boolean update) { setObject(index,Registry.byId(5),value,update); }
    public Optional<WrappedChatComponent> getOptionalChatComponent(int index) { return (Optional<WrappedChatComponent>)getObject(index); }
    public void setOptionalChatComponent(int index,Optional<WrappedChatComponent> value,boolean update) { setObject(index,Registry.byId(6),value,update); }
    public ItemStack getItemStack(int index) { return (ItemStack)getObject(index); }
    public void setItemStack(int index,ItemStack value,boolean update) { setObject(index,Registry.byId(7),value,update); }
    public Boolean getBoolean(int index) { return (Boolean)getObject(index); }
    public void setBoolean(int index,Boolean value,boolean update) { setObject(index,Registry.byId(8),value,update); }
    public Vector3F getVector3F(int index) { return (Vector3F)getObject(index); }
    public void setVector3F(int index,Vector3F value,boolean update) { setObject(index,Registry.byId(9),value,update); }
    public BlockPosition getPosition(int index) { return (BlockPosition)getObject(index); }
    public void setPosition(int index,BlockPosition value,boolean update) { setObject(index,Registry.byId(10),value,update); }
    public Optional<BlockPosition> getOptionalPosition(int index) { return (Optional<BlockPosition>)getObject(index); }
    public void setOptionalPosition(int index,Optional<BlockPosition> value,boolean update) { setObject(index,Registry.byId(11),value,update); }
    public EnumWrappers.Direction getDirection(int index) { return (EnumWrappers.Direction)getObject(index); }
    public void setDirection(int index,EnumWrappers.Direction value,boolean update) { setObject(index,Registry.byId(12),value,update); }
    public Optional<UUID> getOptionalUUID(int index) { return (Optional<UUID>)getObject(index); }
    public void setOptionalUUID(int index,Optional<UUID> value,boolean update) { setObject(index,Registry.byId(13),value,update); }
    public WrappedBlockData getBlockState(int index) { return (WrappedBlockData)getObject(index); }
    public void setBlockState(int index,WrappedBlockData value,boolean update) { setObject(index,Registry.byId(14),value,update); }
    public Optional<WrappedBlockData> getOptionalBlockState(int index) { return (Optional<WrappedBlockData>)getObject(index); }
    public void setOptionalBlockState(int index,Optional<WrappedBlockData> value,boolean update) { setObject(index,Registry.byId(15),value,update); }
    public WrappedParticle<?> getParticle(int index) { return (WrappedParticle<?>)getObject(index); }
    public void setParticle(int index,WrappedParticle<?> value,boolean update) { setObject(index,Registry.byId(16),value,update); }

    public WrappedVillagerData getVillagerData(int index) { return (WrappedVillagerData)getObject(index); }
    public void setVillagerData(int index,WrappedVillagerData value,boolean update) { setObject(index,Registry.byId(18),value,update); }
    public Optional<Integer> getOptionalInteger(int index) { return (Optional<Integer>)getObject(index); }
    public void setOptionalInteger(int index,Optional<Integer> value,boolean update) { setObject(index,Registry.byId(19),value,update); }
    public EnumWrappers.EntityPose getPose(int index) { return (EnumWrappers.EntityPose)getObject(index); }
    public void setPose(int index,EnumWrappers.EntityPose value,boolean update) { setObject(index,Registry.byId(20),value,update); }

    public static class Registry {
        private static final Class<?>[] TYPES={
            Byte.class,Integer.class,Long.class,Float.class,String.class,WrappedChatComponent.class,WrappedChatComponent.class,ItemStack.class,Boolean.class,
            Vector3F.class,BlockPosition.class,BlockPosition.class,EnumWrappers.Direction.class,UUID.class,WrappedBlockData.class,
            WrappedBlockData.class,WrappedParticle.class,List.class,WrappedVillagerData.class,Integer.class,EnumWrappers.EntityPose.class
        };
        static Serializer byId(int id) {
            Class<?> type=switch(id) {
                case 39 -> org.joml.Vector3f.class;
                case 40 -> org.joml.Quaternionf.class;
                case 41 -> WrappedGameProfile.class;
                default -> id>=0 && id<TYPES.length ? TYPES[id] : Integer.class;
            };
            return new Serializer(type,id,id==6 || id==11 || id==13 || id==15 || id==19);
        }
        public static Serializer get(Class<?> c) { return get((Type)c); }
        public static Serializer get(Type t) { return get(t,t==UUID.class); }
        public static Serializer get(Class<?> c,boolean optional) { return get((Type)c,optional); }
        public static Serializer get(Type t,boolean optional) {
            if (t==net.kyori.adventure.text.Component.class || t==net.minecraft.network.chat.Component.class) t=WrappedChatComponent.class;
            if (t==net.minecraft.core.BlockPos.class) t=BlockPosition.class;
            if (t==net.minecraft.world.item.ItemStack.class) t=ItemStack.class;
            if (t==net.minecraft.world.level.block.state.BlockState.class) t=WrappedBlockData.class;
            for (int i=0;i<42;i++) {
                Serializer s=byId(i);
                if (s.getType()==t && s.isOptional()==optional) return s;
            }
            throw new IllegalArgumentException("Unknown metadata type "+t);
        }
        public static Serializer fromHandle(Object o) { return o instanceof Serializer s ? s : byId((Integer)o); }
        public static Serializer getChatComponentSerializer() { return byId(5); }
        public static Serializer getChatComponentSerializer(boolean optional) { return byId(optional?6:5); }
        public static Serializer getItemStackSerializer(boolean optional) { return byId(7); }
        public static Serializer getBlockDataSerializer(boolean optional) { return byId(optional?15:14); }
        public static Serializer getVectorSerializer() { return byId(9); }
        public static Serializer getBlockPositionSerializer(boolean optional) { return byId(optional?11:10); }
        public static Serializer getDirectionSerializer() { return byId(12); }
        public static Serializer getUUIDSerializer(boolean optional) { return byId(13); }
        public static Serializer getNBTCompoundSerializer() { throw new UnsupportedOperationException("No compound serializer in 779"); }
    }
    public static class Serializer extends AbstractWrapper {
        private final Type type;
        private final boolean optional;
        public Serializer(Class<?> type,Object handle,boolean optional) { this((Type)type,handle,optional); }
        public Serializer(Type type,Object handle,boolean optional) {
            super(handle.getClass()); setHandle(handle); this.type=type; this.optional=optional;
        }
        public Class<?> getType() { return type instanceof Class<?> c ? c : null; }
        public Type getGenericType() { return type; }
        public boolean isOptional() { return optional; }
        public String toString() { return type+"#"+handle; }
    }
    public static class WrappedDataWatcherObject {
        private record Key(int index,Serializer serializer) {}
        private final Key key;
        public WrappedDataWatcherObject(Object handle) { key=(Key)handle; }
        public WrappedDataWatcherObject(int index,Serializer serializer) { key=new Key(index,serializer); }
        public int getIndex() { return key.index; }
        public Serializer getSerializer() { return key.serializer; }
        public Object getHandle() { return key; }
        public Class<?> getHandleType() { return Key.class; }
        public void checkSerializer() { Objects.requireNonNull(key.serializer); }
        public boolean equals(Object o) { return o instanceof WrappedDataWatcherObject other && key.equals(other.key); }
        public int hashCode() { return key.hashCode(); }
        public String toString() { return key.toString(); }
    }
}
