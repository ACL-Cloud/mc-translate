package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.google.gson.*;
import io.netty.buffer.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import nativehost.Packets;
import nativehost.Items;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;

public class Wire {
    final ByteBuf b;
    final boolean read;
    private final Frame frame;
    private record StackBytes(ItemStack snapshot,byte[] data) {}
    private static final Map<Frame,IdentityHashMap<ItemStack,StackBytes>> STACKS=Collections.synchronizedMap(new WeakHashMap<>());
    Wire(ByteBuf buffer,boolean read) { this(buffer,read,null); }
    Wire(ByteBuf buffer,boolean read,Frame frame) { b=buffer; this.read=read; this.frame=frame; }

    int v(int n) {
        if (read) {
            int value=0;
            for (int i=0;i<35;i+=7) {
                int next=b.readUnsignedByte();
                value |= (next & 127) << i;
                if (next<128) return value;
            }
            throw new IllegalArgumentException("Invalid VarInt");
        }
        for (int x=n;;x>>>=7) {
            if ((x & ~127)==0) { b.writeByte(x); return n; }
            b.writeByte(x & 127 | 128);
        }
    }
    int count(int size) {
        int n=v(size);
        if (n<0 || n>65536 || read && n>b.readableBytes()) throw new IllegalArgumentException("Invalid count");
        return n;
    }
    ItemStack item(ItemStack item) { return item(item,false); }
    ItemStack item(ItemStack item,boolean creative) {
        if (read) {
            if (b.getByte(b.readerIndex())==0) { b.skipBytes(1); return null; }
            int start=b.readerIndex();
            item=creative ? readCreative() : Items.read(b);
            // Bukkit cannot represent every component. Keep the original bytes until this stack changes.
            if (item!=null && frame!=null) STACKS.computeIfAbsent(frame,k->new IdentityHashMap<>())
                .put(item,new StackBytes(item.clone(),ByteBufUtil.getBytes(b,start,b.readerIndex()-start)));
            return item;
        }
        var originals=item==null ? null : STACKS.get(frame);
        StackBytes original=originals==null ? null : originals.get(item);
        if (original!=null && item.equals(original.snapshot)) b.writeBytes(original.data);
        else if (creative && item!=null && !item.isEmpty()) writeCreative(item);
        else Packets.writeItem(b,item);
        return item;
    }
    private ItemStack readCreative() {
        ByteBuf plain=Unpooled.buffer();
        try {
            Wire out=new Wire(plain,false);
            out.v(v(0)); out.v(v(0));
            int added=out.v(count(0)),removed=out.v(count(0));
            if (added+removed>256) throw new IllegalArgumentException("Too many components");
            for (int i=0;i<added;i++) {
                out.v(v(0));
                int length=v(0);
                if (length<0 || length>b.readableBytes()) throw new IllegalArgumentException("Invalid component length");
                plain.writeBytes(b,length);
            }
            for (int i=0;i<removed;i++) out.v(v(0));
            ItemStack item=Items.read(plain);
            if (plain.isReadable()) throw new IllegalArgumentException("Trailing item data");
            return item;
        } finally { plain.release(); }
    }
    private void writeCreative(ItemStack item) {
        ByteBuf plain=Unpooled.buffer(),single=Unpooled.buffer();
        try {
            Packets.writeItem(plain,item);
            Wire in=new Wire(plain,true),part=new Wire(single,false);
            int amount=v(in.v(0)),id=v(in.v(0)),added=v(in.count(0));
            v(in.count(0));
            // Ask the bridge to measure one component with its own registry and codecs.
            for (int i=0;i<added;i++) {
                int component=v(in.v(0));
                single.clear(); part.v(amount); part.v(id); part.v(1); part.v(0); part.v(component);
                int header=single.writerIndex();
                single.writeBytes(plain,plain.readerIndex(),plain.readableBytes());
                Items.read(single);
                int length=v(single.readerIndex()-header);
                b.writeBytes(plain,length);
            }
            b.writeBytes(plain);
        } finally { plain.release(); single.release(); }
    }
    BlockPosition pos(BlockPosition p) {
        long packed=l(read ? 0 : (long)p.getX()<<38 | ((long)p.getZ()&0x3ffffff)<<12 | p.getY()&4095);
        return read ? new BlockPosition((int)(packed>>38),(int)(packed<<52>>52),(int)(packed<<26>>38)) : p;
    }
    WrappedBlockData block(WrappedBlockData data) {
        if (read) return WrappedBlockData.fromHandle(new net.minecraft.world.level.block.state.BlockState(v(0)));
        v(data==null ? 0 : ((net.minecraft.world.level.block.state.BlockState)data.getHandle()).id()); return data;
    }
    long variableLong(long value) {
        long result=0;
        for (int i=0;i<70;i+=7) {
            int next=u((int)(value&127) | ((value & ~127L)!=0 ? 128 : 0));
            result|=(long)(next&127)<<i;
            if (next<128) return result;
            value>>>=7;
        }
        throw new IllegalArgumentException("Invalid VarLong");
    }
    byte octet(byte x) { if (read) return b.readByte(); b.writeByte(x); return x; }
    int u(int x) { return octet((byte)x)&255; }
    boolean flag(boolean x) { if (read) return b.readBoolean(); b.writeBoolean(x); return x; }
    short s(short x) { if (read) return b.readShort(); b.writeShort(x); return x; }
    int i(int x) { if (read) return b.readInt(); b.writeInt(x); return x; }
    long l(long x) { if (read) return b.readLong(); b.writeLong(x); return x; }
    float f(float x) { if (read) return b.readFloat(); b.writeFloat(x); return x; }
    double d(double x) { if (read) return b.readDouble(); b.writeDouble(x); return x; }
    public CustomPacketPayloadWrapper payload(CustomPacketPayloadWrapper payload) {
        String channel=str(payload.getId().getFullKey());
        byte[] bytes=tail(payload.getPayload());
        if (!read) return payload;
        return new CustomPacketPayloadWrapper(bytes,key(channel));
    }
    static MinecraftKey key(String channel) {
        int split=channel.indexOf(':');
        return split<0 ? new MinecraftKey(channel) : new MinecraftKey(channel.substring(0,split),channel.substring(split+1));
    }
    String optionalString(String x) { return flag(x!=null) ? str(x) : null; }
    void properties(WrappedGameProfile profile) {
        var props=profile.getProperties();
        int n=count(props.size());
        if (read) for (int j=0;j<n;j++) {
            String key=str(null);
            props.put(key,new WrappedSignedProperty(key,str(null),optionalString(null)));
        } else for (var p:props.values()) {
            str(p.getName()); str(p.getValue()); optionalString(p.getSignature());
        }
    }
    WrappedMessageSignature signature(WrappedMessageSignature signature) {
        if (!flag(signature!=null)) return null;
        byte[] data=bytes(read ? null : signature.getBytes(),256);
        return read ? new WrappedMessageSignature(data) : signature;
    }
    UUID uuid(UUID x) {
        if (read) return new UUID(b.readLong(),b.readLong());
        b.writeLong(x.getMostSignificantBits()).writeLong(x.getLeastSignificantBits()); return x;
    }
    byte[] bytes(byte[] x,int size) {
        if (read) {
            if (size<0 || size>b.readableBytes()) throw new IllegalArgumentException("Invalid length");
            x=new byte[size]; b.readBytes(x);
        } else {
            if (x.length!=size) throw new IllegalArgumentException("Invalid length");
            b.writeBytes(x);
        }
        return x;
    }
    byte[] tail(byte[] x) { return bytes(x,read ? b.readableBytes() : x.length); }
    public boolean reading() { return read; }
    public String str(String x) {
        if (read) return new String(bytes(null,v(0)),StandardCharsets.UTF_8);
        byte[] text=x.getBytes(StandardCharsets.UTF_8); v(text.length); b.writeBytes(text); return x;
    }
    WrappedChatComponent optional(WrappedChatComponent x) { return flag(x!=null) ? text(x) : null; }
    public WrappedChatComponent text(WrappedChatComponent x) {
        if (!read) {
            if (x instanceof Original o && o.component==o.getHandle()) b.writeBytes(o.raw);
            else Packets.writeText(b,x==null ? Component.empty() : (Component)x.getHandle());
            return x;
        }
        int start=b.readerIndex();
        try {
            JsonElement value=tag(new ByteBufInputStream(b),b.readUnsignedByte(),0);
            return new Original(value.toString(),ByteBufUtil.getBytes(b,start,b.readerIndex()-start));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    // Preserve NBT tag types and field order when a listener edits a different field.
    private static final class Original extends WrappedChatComponent {
        final Object component;
        final byte[] raw;
        Original(String json,byte[] raw) { super(fromJson(json).getHandle()); component=getHandle(); this.raw=raw; }
    }
    WrappedComponentStyle style(WrappedComponentStyle style) {
        try {
            if (read) return WrappedComponentStyle.fromJson(tag(new ByteBufInputStream(b),b.readUnsignedByte(),0));
            Object value=jsonValue(style.getJson());
            if (!(value instanceof Map<?,?>)) throw new IllegalArgumentException("Expected style compound");
            @SuppressWarnings("unchecked") var compound=(Map<String,Object>)value;
            b.writeBytes(nativehost.Nbt.encode(compound,false));
            return style;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private Object jsonValue(JsonElement json) {
        if (json.isJsonObject()) {
            var result=new LinkedHashMap<String,Object>();
            json.getAsJsonObject().asMap().forEach((key,value)->result.put(key,jsonValue(value)));
            return result;
        }
        if (json.isJsonArray()) return json.getAsJsonArray().asList().stream().map(this::jsonValue).toList();
        var primitive=json.getAsJsonPrimitive();
        if (primitive.isBoolean()) return (byte)(primitive.getAsBoolean()?1:0);
        if (primitive.isString()) return primitive.getAsString();
        if (primitive.getAsDouble()==primitive.getAsInt()) return primitive.getAsInt();
        return primitive.getAsDouble();
    }
    private JsonElement tag(DataInput in,int type,int depth) throws IOException {
        if (depth>64) throw new IOException("NBT too deep");
        return switch(type) {
            case 1 -> new JsonPrimitive(in.readBoolean());
            case 2 -> new JsonPrimitive(in.readShort());
            case 3 -> new JsonPrimitive(in.readInt());
            case 4 -> new JsonPrimitive(in.readLong());
            case 5 -> new JsonPrimitive(in.readFloat());
            case 6 -> new JsonPrimitive(in.readDouble());
            case 8 -> new JsonPrimitive(in.readUTF());
            case 7,9,11,12 -> {
                int child=type==9 ? in.readUnsignedByte() : type==7 ? 1 : type==11 ? 3 : 4;
                int n=in.readInt();
                if (n<0 || n>65536 || n>b.readableBytes()) throw new IOException("Invalid NBT array");
                JsonArray a=new JsonArray();
                for (int k=0;k<n;k++) a.add(tag(in,child,depth+1));
                yield a;
            }
            case 10 -> {
                JsonObject o=new JsonObject();
                for (int t;(t=in.readUnsignedByte())!=0;) o.add(in.readUTF(),tag(in,t,depth+1));
                yield o.size()==1 && o.has("") ? o.get("") : o;
            }
            default -> throw new IOException("Invalid NBT tag");
        };
    }
}
