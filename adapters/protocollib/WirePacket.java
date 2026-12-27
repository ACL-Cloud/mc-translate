package com.comphenix.protocol.injector.netty;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketContainer;
import io.netty.buffer.*;
import java.util.Arrays;
import net.minecraft.network.protocol.game.Frame;

public class WirePacket {
    private final int id;
    private final byte[] payload;
    public WirePacket(PacketType type,byte[] bytes) { this(Frame.format(type).id(),bytes); }
    public WirePacket(int id,byte[] bytes) { this.id=id; payload=bytes; }
    public static WirePacket fromPacket(PacketContainer p) { return new WirePacket(p.getId(),bytesFromPacket(p)); }
    public static WirePacket fromPacket(Object handle) { return fromPacket(PacketContainer.fromPacket(handle)); }
    public static byte[] bytesFromPacket(PacketContainer p) {
        ByteBuf b=(ByteBuf)p.serializeToBuffer();
        try { return ByteBufUtil.getBytes(b); } finally { b.release(); }
    }
    public static void writeVarInt(ByteBuf out,int value) { Frame.id(out,value,false); }
    public static int readVarInt(ByteBuf in) { return Frame.id(in,0,true); }
    public int getId() { return id; }
    public byte[] getBytes() { return payload; }
    public void writeId(ByteBuf out) { writeVarInt(out,id); }
    public void writeBytes(ByteBuf out) { out.writeBytes(payload); }
    public void writeFully(ByteBuf out) { writeId(out); writeBytes(out); }
    public ByteBuf serialize() { ByteBuf b=Unpooled.buffer(payload.length+5); writeFully(b); return b; }
    public boolean equals(Object o) { return o instanceof WirePacket p && id==p.id && Arrays.equals(payload,p.payload); }
    public int hashCode() { return 31*id+Arrays.hashCode(payload); }
    public String toString() { return "WirePacket("+id+", "+payload.length+" bytes)"; }
}
