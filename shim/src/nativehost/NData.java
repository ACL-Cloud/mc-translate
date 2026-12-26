package nativehost;

import java.io.IOException;
import java.util.*;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.mockbukkit.mockbukkit.persistence.PersistentDataContainerMock;

final class NData extends PersistentDataContainerMock {
    private final NEntityLink link;
    NData(NEntityLink link) {
        this.link=link;
        String s=(String)link.request("data");
        if(s!=null) readFromBytes(Base64.getDecoder().decode(s),true);
    }
    private void save() {
        byte[] raw=serializeToBytes();
        if(raw.length!=0) link.request("setdata",Base64.getEncoder().encodeToString(raw));
    }
    @Override public <T,Z> void set(NamespacedKey k,PersistentDataType<T,Z> t,Z v) { super.set(k,t,v); save(); }
    @Override public void remove(NamespacedKey k) { super.remove(k); save(); }
    @Override public byte[] serializeToBytes() {
        try { return Nbt.encode(serialize(),true); }
        catch(IOException e) { return new byte[0]; }
    }
    @Override public void readFromBytes(byte[] bytes,boolean clear) {
        try {
            var values=deserialize(Nbt.decode(bytes,true));
            if(clear) for(var key:Set.copyOf(getKeys())) super.remove(key);
            values.copyTo(this,true);
        } catch(IOException ignored) {}
    }
}
