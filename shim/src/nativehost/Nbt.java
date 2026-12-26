package nativehost;

import java.io.*;
import java.util.*;

final class Nbt {
    private static final List<Class<?>> TYPES=List.of(Void.class,Byte.class,Short.class,Integer.class,Long.class,Float.class,Double.class,byte[].class,String.class,List.class,Map.class,int[].class,long[].class);
    static int tag(Object v) {
        if(v instanceof List) return 9;
        if(v instanceof Map) return 10;
        return Math.max(0,TYPES.indexOf(v.getClass()));
    }
    static final class Items extends ArrayList<Object> {
        final int type;
        Items(int type) { this.type=type; }
    }
    private static int size(DataInputStream in,int width) throws IOException {
        int n=in.readInt();
        if(n<0 || n>in.available()/width) throw new IOException("Invalid NBT length");
        return n;
    }
    private static Object read(DataInputStream in,int type,int depth) throws IOException {
        if(depth>128) throw new IOException("NBT too deep");
        return switch(type) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> in.readNBytes(size(in,1));
            case 8 -> in.readUTF();
            case 9 -> {
                Items list=new Items(in.readUnsignedByte());
                for(int n=size(in,1);n>0;n--) list.add(read(in,list.type,depth+1));
                yield list;
            }
            case 10 -> {
                Map<String,Object> map=new LinkedHashMap<>();
                for(int t;(t=in.readUnsignedByte())!=0;) map.put(in.readUTF(),read(in,t,depth+1));
                yield map;
            }
            case 11 -> { int[] a=new int[size(in,4)]; for(int i=0;i<a.length;i++) a[i]=in.readInt(); yield a; }
            case 12 -> { long[] a=new long[size(in,8)]; for(int i=0;i<a.length;i++) a[i]=in.readLong(); yield a; }
            default -> throw new IOException("Invalid NBT type");
        };
    }
    private static void write(DataOutputStream out,Object v) throws IOException {
        switch(v) {
            case Byte n -> out.writeByte(n);
            case Short n -> out.writeShort(n);
            case Integer n -> out.writeInt(n);
            case Long n -> out.writeLong(n);
            case Float n -> out.writeFloat(n);
            case Double n -> out.writeDouble(n);
            case byte[] a -> { out.writeInt(a.length); out.write(a); }
            case String s -> out.writeUTF(s);
            case List<?> l -> {
                int type=l.isEmpty() ? (l instanceof Items a?a.type:0) : tag(l.getFirst());
                out.writeByte(type); out.writeInt(l.size());
                for(Object e:l) { if(tag(e)!=type) throw new IOException("Mixed NBT list"); write(out,e); }
            }
            case Map<?,?> m -> {
                for(var entry:m.entrySet()) {
                    int id=tag(entry.getValue());
                    if(id==0) throw new IOException("Unsupported tag");
                    out.writeByte(id); out.writeUTF(entry.getKey().toString()); write(out,entry.getValue());
                }
                out.writeByte(0);
            }
            case int[] a -> { out.writeInt(a.length); for(int n:a) out.writeInt(n); }
            case long[] a -> { out.writeInt(a.length); for(long n:a) out.writeLong(n); }
            default -> throw new IOException("Unsupported tag");
        }
    }
    @SuppressWarnings("unchecked")
    static Map<String,Object> decode(byte[] bytes,boolean named) throws IOException {
        var in=new DataInputStream(new ByteArrayInputStream(bytes));
        if(in.readByte()!=10) throw new IOException("Expected compound");
        if(named) in.readUTF();
        var result=(Map<String,Object>)read(in,10,0);
        if(in.available()!=0) throw new IOException("Trailing NBT");
        return result;
    }
    static byte[] encode(Map<String,Object> map,boolean named) throws IOException {
        var bytes=new ByteArrayOutputStream();
        var out=new DataOutputStream(bytes);
        out.writeByte(10);
        if(named) out.writeUTF("");
        write(out,map);
        return bytes.toByteArray();
    }
}
