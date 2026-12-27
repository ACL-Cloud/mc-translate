package com.comphenix.protocol.wrappers;

public class WrappedVillagerData extends AbstractWrapper implements ClonableWrapper {
    public enum Profession { NONE, ARMORER, BUTCHER, CARTOGRAPHER, CLERIC, FARMER, FISHERMAN, FLETCHER,
        LEATHERWORKER, LIBRARIAN, MASON, NITWIT, SHEPHERD, TOOLSMITH, WEAPONSMITH }
    public enum Type { DESERT, JUNGLE, PLAINS, SAVANNA, SNOW, SWAMP, TAIGA }
    private record Data(Type type,Profession profession,int level) {}
    private WrappedVillagerData(Object o) { super(Data.class); setHandle(o); }
    public static WrappedVillagerData fromHandle(Object o) { return new WrappedVillagerData(o); }
    public static WrappedVillagerData fromValues(Type type,Profession job,int level) { return fromHandle(new Data(type,job,level)); }
    public static Class<?> getNmsClass() { return Data.class; }
    public int getLevel() { return ((Data)handle).level; }
    public Type getType() { return ((Data)handle).type; }
    public Profession getProfession() { return ((Data)handle).profession; }
    public WrappedVillagerData deepClone() { return fromHandle(handle); }
}
