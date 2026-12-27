package ROOT.axapi.nms.v26_4;

import ROOT.axapi.items.*;
import ROOT.axapi.items.nbt.*;
import ROOT.axapi.packet.FriendlyByteBuf;
import ROOT.axapi.utils.Vector3d;
import io.netty.buffer.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import nativehost.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.inventory.data.ItemData;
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
    public WrappedItemStack readItemStack(WrappedItemStack.CodecData codec) {
        int count = readVarInt();
        return count==0 ? new Stack(null) : item(readVarInt(),count,false);
    }
    public void writeItemStack(WrappedItemStack item,WrappedItemStack.CodecData codec) {
        Packets.writeItem(b,item==null ? null : item.toBukkit());
    }
    public WrappedItemStack readItemCost() { return item(readVarInt(),readVarInt(),true); }
    public void writeItemCost(WrappedItemStack item) { Packets.writeItemCost(b,item.toBukkit()); }
    private int length(int max) {
        int n = readVarInt();
        if (n<0 || n>max || n>b.readableBytes()) throw new IllegalArgumentException("Invalid list length");
        return n;
    }
    private <T> List<T> list(java.util.function.Supplier<T> read) {
        List<T> result = new ArrayList<>();
        for (int i=length(4096);i>0;i--) result.add(read.get());
        return result;
    }
    private Object text() { return Binary.plain(Binary.read(b)); }
    private Map<String,Object> profile() {
        Map<String,Object> p = new HashMap<>();
        boolean full = readBoolean();
        if (full) {
            p.put("id",readUUID().toString());
            p.put("name",readUTF(16));
        } else {
            if (readBoolean()) p.put("name",readUTF(16));
            if (readBoolean()) p.put("id",readUUID().toString());
        }
        p.put("properties",list(() -> {
            var prop = new HashMap<String,String>();
            prop.put("name",readUTF(64)); prop.put("value",readUTF());
            if (readBoolean()) prop.put("signature",readUTF(1024));
            return prop;
        }));
        for (String part : List.of("texture","cape","elytra")) if (readBoolean()) p.put(part,readUTF());
        if (readBoolean()) p.put("model",readBoolean() ? "slim" : "wide");
        return p;
    }
    private WrappedItemStack item(int id,int count,boolean cost) {
        int added = length(256),removed = cost ? 0 : length(256);
        Map<String,Object> patch = new LinkedHashMap<>();
        for (int i=0;i<added;i++) {
            int type = readVarInt();
            String key = key(type);
            Object data = switch (type) {
                case 0 -> Binary.plain(Binary.read(b));
                case 1,2,3,19,49 -> readVarInt();
                case 4 -> Map.of();
                case 6,9 -> text();
                case 10 -> readUTF();
                case 11 -> list(this::text);
                case 13,46 -> {
                    Map<String,Integer> ench = new LinkedHashMap<>();
                    for (int n=length(256);n>0;n--) ench.put("minecraft:"+Packets.ENCHANTMENTS.get(readVarInt()),readVarInt());
                    yield ench;
                }
                case 17 -> Map.of("floats",list(this::readFloat),"flags",list(this::readBoolean),
                    "strings",list(this::readUTF),"colors",list(this::readInt));
                case 21 -> readBoolean();
                case 48 -> readInt();
                case 73 -> profile();
                default -> throw new IllegalArgumentException("Unknown item component "+type);
            };
            patch.put(key,data);
        }
        for (int i=0;i<removed;i++) patch.put("!"+key(readVarInt()),Map.of());
        return new Stack(ItemData.load(Map.of("id","minecraft:"+Packets.itemName(id),"count",count,"components",patch)));
    }
    private static String key(int type) {
        return "minecraft:"+switch (type) {
            case 0 -> "custom_data";
            case 1 -> "max_stack_size";
            case 2 -> "max_damage";
            case 3 -> "damage";
            case 4 -> "unbreakable";
            case 6 -> "custom_name";
            case 9 -> "item_name";
            case 10 -> "item_model";
            case 11 -> "lore";
            case 13 -> "enchantments";
            case 17 -> "custom_model_data";
            case 19 -> "repair_cost";
            case 21 -> "enchantment_glint_override";
            case 46 -> "stored_enchantments";
            case 48 -> "dyed_color";
            case 49 -> "map_id";
            case 73 -> "profile";
            default -> throw new IllegalArgumentException("Unknown item component "+type);
        };
    }
    public Optional<WrappedItemStack> readOptionalItemCost() { return readBoolean() ? Optional.of(readItemCost()) : Optional.empty(); }
    public void writeOptionalItemCost(Optional<WrappedItemStack> item) { writeBoolean(item.isPresent()); item.ifPresent(this::writeItemCost); }
    record Hash(int id,int count,Map<Integer,Integer> added,List<Integer> removed) implements HashedStack {
        static Hash of(ItemStack item,HashGenerator generator) {
            if (item==null || item.isEmpty()) return new Hash(0,0,Map.of(),List.of());
            Map<Integer,Integer> added = new LinkedHashMap<>();
            List<Integer> removed = new ArrayList<>();
            var patch = ItemData.components(item.getItemMeta(),item.getType());
            for (int type : new int[]{0,1,2,3,4,6,9,10,11,13,17,19,21,46,48,49,73}) {
                String name = key(type);
                if (patch.containsKey(name)) added.put(type,generator.apply(patch.get(name)));
                if (patch.containsKey("!"+name)) removed.add(type);
            }
            if (added.size()+removed.size()!=patch.size()) throw new IllegalArgumentException("Unmapped hashed item component");
            return new Hash(Packets.itemId(item),item.getAmount(),added,removed);
        }
        public boolean matches(WrappedItemStack item,HashGenerator generator) {
            return equals(of(item==null ? null : item.toBukkit(),generator));
        }
    }
    public HashedStack readHashedStack() {
        if (!readBoolean()) return new Hash(0,0,Map.of(),List.of());
        int id = readVarInt(), count = readVarInt();
        Map<Integer,Integer> added = new LinkedHashMap<>();
        for (int n=length(256);n>0;n--) added.put(readVarInt(),readInt());
        return new Hash(id,count,added,list(this::readVarInt));
    }
    public void writeHashedStack(HashedStack stack) {
        if (stack==null || ((Hash)stack).count()==0) { writeBoolean(false); return; }
        Hash hash = (Hash)stack;
        writeBoolean(true); writeVarInt(hash.id); writeVarInt(hash.count);
        writeVarInt(hash.added.size());
        hash.added.forEach((id,value) -> { writeVarInt(id); writeInt(value); });
        writeVarInt(hash.removed.size()); hash.removed.forEach(this::writeVarInt);
    }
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
