package ROOT.nms.v26_4;

import ROOT.items.*;
import ROOT.items.nbt.*;
import ROOT.packet.FriendlyByteBuf;
import ROOT.utils.Vector3d;
import io.netty.buffer.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import nativehost.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Vector;

final class Buffer implements FriendlyByteBuf {
    final ByteBuf b;
    Buffer() { this(Unpooled.buffer()); }
    Buffer(ByteBuf b) { this.b = b; }
    byte[] bytes() { return ByteBufUtil.getBytes(b); }
    public FriendlyByteBuf copy() { return new Buffer(b.copy()); }
    public FriendlyByteBuf slice(int start,int length) { return new Buffer(b.slice(start,length)); }
    public FriendlyByteBuf readBytes(int n) { return new Buffer(b.readBytes(n)); }
    public void writeBytes(FriendlyByteBuf other) { b.writeBytes(((Buffer)other).b); }
    public int readableBytes() { return b.readableBytes(); }
    public void release() { b.release(); }
    public int readVarInt() { return Packets.readInt(b); }
    public void writeVarInt(int n) { writeVarLong(Integer.toUnsignedLong(n)); }
    public void writeVarLong(long n) {
        while ((n & ~127L) != 0) { b.writeByte((int)n | 128); n >>>= 7; }
        b.writeByte((int)n);
    }
    public long readVarLong() {
        long n = 0;
        for (int i=0;i<64;i+=7) {
            int v = readUnsignedByte();
            n |= (long)(v&127)<<i;
            if (v<128) return n;
        }
        throw new IllegalArgumentException("Invalid VarLong");
    }
    public byte[] readByteArray() { return readByteArray(readableBytes()); }
    public byte[] readByteArray(int max) {
        int n = readVarInt();
        if (n<0 || n>max || n>readableBytes()) throw new IllegalArgumentException("Invalid length");
        byte[] value = new byte[n];
        b.readBytes(value);
        return value;
    }
    public void writeByteArray(byte[] data) { writeVarInt(data.length); b.writeBytes(data); }
    public String readUTF() { return readUTF(32767); }
    public String readUTF(int max) {
        String s = new String(readByteArray(3*max),StandardCharsets.UTF_8);
        if (s.length()>max) throw new IllegalArgumentException("String too long");
        return s;
    }
    public void writeUTF(String s) { writeByteArray(s.getBytes(StandardCharsets.UTF_8)); }
    public Key readResourceLocation() { return Key.key(readUTF()); }
    public void writeResourceLocation(Key key) { writeUTF(key.asString()); }
    public void writeBlockData(BlockData data) { writeVarInt(Blocks.id(data.getAsString())); }
    public BlockData readBlockData() { return Bukkit.createBlockData(Blocks.text(readVarInt())); }
    public void writeLpVec3(Vector3d v) { Packets.writeMotion(b,new Vector(v.x(),v.y(),v.z())); }
    public Vector3d readLpVec3() {
        long bits = b.readUnsignedByte();
        if (bits == 0) return new Vector3d();
        bits |= b.readUnsignedByte()<<8 | b.readUnsignedInt()<<16;
        long scale = bits&3;
        if ((bits&4)!=0) scale |= Integer.toUnsignedLong(readVarInt())<<2;
        return new Vector3d(axis(bits>>3,scale),axis(bits>>18,scale),axis(bits>>33,scale));
    }
    private double axis(long n,long scale) { return (Math.min(n&32767,32766)/16383.0-1)*scale; }
    public WrappedItemStack readItemStack(WrappedItemStack.CodecData codec) { return new Stack(Items.read(b)); }
    public void writeItemStack(WrappedItemStack item,WrappedItemStack.CodecData codec) { Items.write(b,item == null ? null : item.toBukkit()); }
    public WrappedItemStack readItemCost() { throw new UnsupportedOperationException("Item cost"); }
    public void writeItemCost(WrappedItemStack item) { throw new UnsupportedOperationException("Item cost"); }
    public Optional<WrappedItemStack> readOptionalItemCost() { return readBoolean() ? Optional.of(readItemCost()) : Optional.empty(); }
    public void writeOptionalItemCost(Optional<WrappedItemStack> item) { writeBoolean(item.isPresent()); item.ifPresent(this::writeItemCost); }
    public HashedStack readHashedStack() { throw new UnsupportedOperationException("Hashed stack"); }
    public void writeHashedStack(HashedStack stack) { throw new UnsupportedOperationException("Hashed stack"); }
    public void writeComponent(Component c) { Packets.writeText(b,c); }
    public Component readComponent() { return Binary.component(b); }
    public void writeNBT(CompoundTag tag) { Binary.write(b,tag); }
    public CompoundTag readNBT() { return (CompoundTag)Binary.read(b); }
    public byte readByte() { return b.readByte(); }
    public void writeByte(int x) { b.writeByte(x); }
    public short readShort() { return b.readShort(); }
    public void writeShort(int x) { b.writeShort(x); }
    public int readInt() { return b.readInt(); }
    public void writeInt(int x) { b.writeInt(x); }
    public long readLong() { return b.readLong(); }
    public void writeLong(long x) { b.writeLong(x); }
    public float readFloat() { return b.readFloat(); }
    public void writeFloat(float x) { b.writeFloat(x); }
    public double readDouble() { return b.readDouble(); }
    public void writeDouble(double x) { b.writeDouble(x); }
    public boolean readBoolean() { return b.readBoolean(); }
    public void writeBoolean(boolean x) { b.writeBoolean(x); }
    public short readUnsignedByte() { return b.readUnsignedByte(); }
    public int readUnsignedShort() { return b.readUnsignedShort(); }
    public int readerIndex() { return b.readerIndex(); }
    public void readerIndex(int i) { b.readerIndex(i); }
    public int writerIndex() { return b.writerIndex(); }
    public void writerIndex(int i) { b.writerIndex(i); }
}
