package com.comphenix.protocol.injector;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketContainer;
import com.google.common.collect.ImmutableList;
import java.util.List;
import net.minecraft.network.protocol.game.Frame;

public class PacketConstructor {
    public static final PacketConstructor DEFAULT=new PacketConstructor(null,List.of());
    private final PacketType type;
    private final ImmutableList<Unwrapper> unwrappers;
    private PacketConstructor(PacketType type,List<Unwrapper> list) { this.type=type; unwrappers=ImmutableList.copyOf(list); }
    public interface Unwrapper { Object unwrapItem(Object value); }
    public static Class<?> getClass(Object o) { return o instanceof Class<?> c ? c : o.getClass(); }
    public ImmutableList<Unwrapper> getUnwrappers() { return unwrappers; }
    public int getPacketID() { return Frame.format(type).id(); }
    public PacketType getType() { return type; }
    public PacketConstructor withUnwrappers(List<Unwrapper> list) { return new PacketConstructor(type,list); }
    public PacketConstructor withPacket(PacketType type,Object[] values) { return new PacketConstructor(type,unwrappers); }
    public PacketContainer createPacket(Object... args) {
        PacketContainer p=new PacketContainer(type);
        var modifier=p.getModifier();
        for (int i=0;i<args.length;i++) {
            Object value=args[i];
            Class<?> expected=modifier.getField(i).getType();
            if (value!=null && !expected.isInstance(value)) {
                if (expected==com.comphenix.protocol.wrappers.WrappedChatComponent.class && value instanceof net.kyori.adventure.text.Component)
                    value=com.comphenix.protocol.wrappers.WrappedChatComponent.fromHandle(value);
                else for (Unwrapper unwrap:unwrappers) {
                    Object candidate=unwrap.unwrapItem(value);
                    if (candidate!=null && expected.isInstance(candidate)) { value=candidate; break; }
                }
            }
            modifier.write(i,value);
        }
        return p;
    }
}
