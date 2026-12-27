package ROOT.axapi.nms.v26_4;

import ROOT.axapi.items.nbt.*;
import com.google.gson.Gson;
import io.netty.buffer.*;
import java.io.*;
import java.util.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

final class Binary {
    private static final List<Class<?>> TYPES = List.of(Void.class,Byte.class,Short.class,Integer.class,Long.class,
        Float.class,Double.class,byte[].class,String.class,Tags.Sequence.class,Tags.class,int[].class,long[].class);
    static void write(ByteBuf out,CompoundTag tag) {
        try {
            out.writeByte(tag == null ? 0 : 10);
            if (tag != null) payload(new ByteBufOutputStream(out),tag);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static Object unwrap(Object value) {
        return value instanceof Tag t && !(value instanceof Tags || value instanceof Tags.Sequence) ? t.getParent() : value;
    }
    private static int type(Object value) {
        Object v = unwrap(value);
        int id = TYPES.indexOf(v.getClass());
        if (id < 0) throw new IllegalArgumentException("Invalid tag "+v.getClass());
        return id;
    }
    private static void payload(ByteBufOutputStream out,Object value) throws IOException {
        switch (unwrap(value)) {
            case Tags t -> {
                for (var entry : t.data.entrySet()) {
                    if (unwrap(entry.getValue()) instanceof Component c) {
                        ByteBuf b = Unpooled.buffer();
                        try {
                            Packets.writeText(b,c);
                            out.writeByte(b.readByte()); out.writeUTF(entry.getKey()); out.buffer().writeBytes(b);
                        } finally { b.release(); }
                    } else {
                        out.writeByte(type(entry.getValue())); out.writeUTF(entry.getKey()); payload(out,entry.getValue());
                    }
                }
                out.writeByte(0);
            }
            case Tags.Sequence s -> {
                int id = s.values.isEmpty() ? 0 : type(s.values.getFirst());
                out.writeByte(id); out.writeInt(s.values.size());
                for (Tag t : s.values) {
                    if (type(t)!=id) throw new IOException("Mixed tag list");
                    payload(out,t);
                }
            }
            case String x -> out.writeUTF(x);
            case Byte x -> out.writeByte(x);
            case Short x -> out.writeShort(x);
            case Integer x -> out.writeInt(x);
            case Long x -> out.writeLong(x);
            case Float x -> out.writeFloat(x);
            case Double x -> out.writeDouble(x);
            case byte[] a -> { out.writeInt(a.length); out.write(a); }
            case int[] a -> { out.writeInt(a.length); for (int n : a) out.writeInt(n); }
            case long[] a -> { out.writeInt(a.length); for (long n : a) out.writeLong(n); }
            default -> throw new IOException("Invalid tag");
        }
    }
    static Object read(ByteBuf b) {
        try { return value(new ByteBufInputStream(b),b.readUnsignedByte(),0); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static int size(ByteBufInputStream in,int width) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > in.available()/width) throw new IOException("Bad length");
        return count;
    }
    private static Object value(ByteBufInputStream in,int id,int depth) throws IOException {
        if (depth > 96) throw new IOException("Tag nesting limit");
        return switch (id) {
            case 0 -> null;
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> in.readNBytes(size(in,1));
            case 8 -> in.readUTF();
            case 9 -> {
                var list = new Tags.Sequence();
                int kind = in.readUnsignedByte();
                for (int i=size(in,1);i>0;i--) {
                    Object item = value(in,kind,depth+1);
                    list.add(item instanceof Tag t ? t : () -> item);
                }
                yield list;
            }
            case 10 -> {
                Tags tags = new Tags();
                for (int kind;(kind=in.readUnsignedByte())!=0;) tags.data.put(in.readUTF(),value(in,kind,depth+1));
                yield tags;
            }
            case 11 -> { int[] a = new int[size(in,4)]; for (int i=0;i<a.length;i++) a[i]=in.readInt(); yield a; }
            case 12 -> { long[] a = new long[size(in,8)]; for (int i=0;i<a.length;i++) a[i]=in.readLong(); yield a; }
            default -> throw new IOException("Unknown tag "+id);
        };
    }
    static Object plain(Object raw) {
        return switch (unwrap(raw)) {
            case Tags t -> {
                var map = new HashMap<String,Object>();
                t.data.forEach((k,v) -> map.put(k,plain(v)));
                yield map;
            }
            case Tags.Sequence list -> list.values.stream().map(Binary::plain).toList();
            case Byte x -> x!=0;
            default -> unwrap(raw);
        };
    }
    static Component component(ByteBuf in) {
        return GsonComponentSerializer.gson().deserialize(new Gson().toJson(plain(read(in))));
    }
}
