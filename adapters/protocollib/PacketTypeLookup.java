package com.comphenix.protocol;

import com.comphenix.protocol.PacketType.Protocol;
import com.comphenix.protocol.PacketType.Sender;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.game.Frame;

final class PacketTypeLookup {
    private record Side(Protocol protocol,Sender sender) {}
    private record Id(Side side,int number) {}
    private final Map<Id,PacketType> numbers=new ConcurrentHashMap<>();
    private final Map<String,Set<PacketType>> names=new ConcurrentHashMap<>();
    private final ClassLookup classes=new ClassLookup();

    private static final Map<Integer,PacketType> WIRE=new HashMap<>();
    static {
        // The jar's play IDs predate protocol 779. The parser and channel must agree.
        for (var f:Frame.FORMATS) WIRE.put(f.type().isServer()?f.id():~f.id(),f.type());
        WIRE.put(~1,PacketType.Play.Client.USE_ENTITY);
    }
    static PacketType wire(boolean out,int id) { return id<0 ? null : WIRE.get(out?id:~id); }
    PacketTypeLookup() {
        names.computeIfAbsent("BLOCK_PLACE",k->ConcurrentHashMap.newKeySet()).add(PacketType.Play.Client.USE_ITEM_ON);
    }
    public PacketTypeLookup addPacketTypes(Iterable<? extends PacketType> types) {
        for (PacketType t:types) {
            names.computeIfAbsent(t.name(),k->ConcurrentHashMap.newKeySet()).add(t);
            Side side=new Side(t.getProtocol(),t.getSender());
            if (t.getProtocol()!=Protocol.PLAY && t.getCurrentId()>=0)
                numbers.putIfAbsent(new Id(side,t.getCurrentId()),t);
            var map=classes.getMap(t.getProtocol(),t.getSender());
            for (String alias:t.getClassNames()) map.putIfAbsent(alias,t);
        }
        return this;
    }
    public Collection<PacketType> getFromName(String name) { return Collections.unmodifiableSet(names.getOrDefault(name,Set.of())); }
    public PacketType getFromLegacy(int id) { return null; }
    public PacketType getFromLegacy(int id,Sender sender) { return null; }
    public PacketType getFromCurrent(Protocol p,Sender s,int id) {
        if (p!=Protocol.PLAY) return numbers.get(new Id(new Side(p,s),id));
        PacketType t=wire(s==Sender.SERVER,id);
        return t!=null && t.getProtocol()==p ? t : null;
    }
    public PacketType getFromCurrent(Protocol p,Sender s,String name) { return classes.getMap(p,s).get(name); }
    public ClassLookup getClassLookup() { return classes; }
    public static final class ClassLookup {
        private final Map<Side,Map<String,PacketType>> bySide=new ConcurrentHashMap<>();
        public Map<String,PacketType> getMap(Protocol p,Sender s) {
            return bySide.computeIfAbsent(new Side(p,s),k->new ConcurrentHashMap<>());
        }
    }
}
