package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.wrappers.WrappedDataWatcher.*;

public final class WrappedWatchableObject extends AbstractWrapper {
    private static class State {
        WrappedDataValue value;
        boolean dirty;
    }
    public WrappedWatchableObject(Object handle) { super(State.class); setHandle(handle); }
    public WrappedWatchableObject(int index,Object value) { this(new WrappedDataWatcherObject(index,Registry.get(value.getClass())),value); }
    public WrappedWatchableObject(WrappedDataWatcherObject k,Object v) {
        this(new State()); ((State)handle).value=new WrappedDataValue(k.getIndex(),k.getSerializer(),v);
    }
    private WrappedDataValue value() { return ((State)handle).value; }
    public WrappedDataWatcherObject getWatcherObject() { return new WrappedDataWatcherObject(getIndex(),value().getSerializer()); }
    public int getIndex() { return value().getIndex(); }
    public Object getValue() { return value().getValue(); }
    public void setValue(Object v) { setValue(v,false); }
    public Object getRawValue() { return value().getRawValue(); }
    public void setValue(Object v,boolean update) { value().setValue(v); if (update) setDirtyState(true); }
    public boolean getDirtyState() { return ((State)handle).dirty; }
    public void setDirtyState(boolean dirty) { ((State)handle).dirty=dirty; }
    public boolean equals(Object o) {
        return o instanceof WrappedWatchableObject other && getWatcherObject().equals(other.getWatcherObject())
            && java.util.Objects.equals(getValue(),other.getValue());
    }
    public int hashCode() { return java.util.Objects.hash(getWatcherObject(),getValue()); }
    public String toString() { return getIndex()+"="+getValue(); }
}
