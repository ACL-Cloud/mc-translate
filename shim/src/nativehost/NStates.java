package nativehost;

import static nativehost.Convert.*;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.EntityType;
import org.mockbukkit.mockbukkit.block.state.*;
import org.mockbukkit.mockbukkit.profile.PlayerProfileMock;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.kyori.adventure.text.Component;
import com.google.gson.Gson;

public final class NStates {
    private static final Gson JSON=new Gson();
    private final NBlock at;
    private final Map<String,Object> nbt;
    private final boolean named;

    private NStates(NBlock block,Map<String,Object> data,boolean named) {
        this.at=block; this.nbt=data; this.named=named;
    }
    static BlockState read(NBlock at) {
        var data=at.getBlockData();
        BlockStateMock state;
        if(data instanceof org.bukkit.block.data.type.Chest) state=new NChest(at);
        else {
            state=BlockStateMockFactory.mock(at);
            if(state instanceof Sign || state instanceof Skull || state instanceof CreatureSpawner) {
                var raw=list(at.request("nbt"));
                if(raw!=null) {
                    byte[] bytes=new byte[raw.size()];
                    for(int i=0;i<bytes.length;i++) bytes[i]=((Number)raw.get(i)).byteValue();
                    for(boolean named:new boolean[]{true,false}) try {
                        state=new NStates(at,Nbt.decode(bytes,named),named).load(state);
                        break;
                    } catch(IOException ignored) {}
                }
            }
        }
        state.setBlockData(data);
        return state;
    }
    static boolean apply(NBlock at,BlockState state,boolean force,boolean physics) {
        if(!force && at.getType()!=state.getType()) return false;
        if(!at.getBlockData().equals(state.getBlockData())) at.setBlockData(state.getBlockData(),physics);
        return true;
    }
    public static Map<String,Object> data(String world,int x,int y,int z) { return data((NBlock)Bukkit.getWorld(world).getBlockAt(x,y,z)); }
    public static void data(String world,int x,int y,int z,Map<String,Object> data) { data((NBlock)Bukkit.getWorld(world).getBlockAt(x,y,z),data); }
    /** What plugins keep on a block. */
    static Map<String,Object> data(NBlock at) {
        if(at.request("pdc") instanceof String s) try { return Nbt.decode(Base64.getDecoder().decode(s),true); } catch(IOException ignored) {}
        return new HashMap<>();
    }
    static void data(NBlock at,Map<String,Object> data) {
        try { at.request("setpdc",data.isEmpty()?null:Base64.getEncoder().encodeToString(Nbt.encode(data,true))); }
        catch(IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    /** After an update of the state: what a plugin wrote in it goes to the block. */
    static void keep(NBlock at,BlockState state) {
        if(state instanceof TileStateMock tile && tile.getPersistentDataContainer().isChanged()) data(at,tile.getPersistentDataContainer().serialize());
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> child(Map<String,Object> parent,String key) {
        if(!(parent.get(key) instanceof Map)) parent.put(key,new LinkedHashMap<>());
        return (Map<String,Object>)parent.get(key);
    }
    private BlockStateMock load(BlockStateMock state) {
        if(state instanceof Sign) {
            var sign=new SignStateMock(at) {
                @Override public boolean update(boolean force,boolean physics) { return save(this,force,physics); }
            };
            for(Side side:Side.values()) {
                var face=child(nbt,low(side)+"_text");
                if(face.get("messages") instanceof List<?> lines) for(int j=0;j<Math.min(4,lines.size());j++) {
                    Object line=lines.get(j);
                    Component value;
                    if(line instanceof String s && !s.startsWith("{") && !s.startsWith("\"")) value=Component.text(s);
                    else try { value=text(line instanceof String?line:JSON.toJson(line)); }
                    catch(RuntimeException invalid) { value=Component.empty(); }
                    sign.getSide(side).line(j,value);
                }
            }
            return sign;
        }
        if(state instanceof Skull) {
            var skull=new SkullStateMock(at) {
                @Override public boolean update(boolean force,boolean physics) { return save(this,force,physics); }
            };
            var p=child(nbt,"profile");
            UUID id=null;
            if(p.get("id") instanceof int[] a && a.length==4) id=new UUID(((long)a[0]<<32)|Integer.toUnsignedLong(a[1]),((long)a[2]<<32)|Integer.toUnsignedLong(a[3]));
            if(id!=null || p.get("name") instanceof String) {
                var profile=new PlayerProfileMock((String)p.get("name"),id);
                if(p.get("properties") instanceof List<?> props) for(Object entry:props)
                    if(entry instanceof Map<?,?> m && m.get("name") instanceof String key && m.get("value") instanceof String value)
                        profile.setProperty(new ProfileProperty(key,value,(String)m.get("signature")));
                skull.setPlayerProfile(profile);
            }
            return skull;
        }
        var spawner=new CreatureSpawnerStateMock(at) {
            @Override public boolean update(boolean force,boolean physics) { return save(this,force,physics); }
        };
        org.mockbukkit.mockbukkit.inventory.data.Special.spawner(nbt,spawner);
        return spawner;
    }
    private boolean save(BlockState state,boolean force,boolean physics) {
        if(!apply(at,state,force,physics)) return false;
        if(state instanceof Sign sign) for(Side side:Side.values()) {
            var face=child(nbt,low(side)+"_text");
            boolean legacy=face.get("messages") instanceof List<?> l && !l.isEmpty() && l.getFirst() instanceof String s && (s.startsWith("{") || s.startsWith("\""));
            face.put("messages",sign.getSide(side).lines().stream().map(c->legacy?json(c):component(c)).toList());
        }
        if(state instanceof CreatureSpawner spawner) org.mockbukkit.mockbukkit.inventory.data.Special.spawner(spawner,nbt);
        if(state instanceof Skull skull) {
            var profile=skull.getPlayerProfile();
            if(profile==null) nbt.remove("profile");
            else {
                var map=child(nbt,"profile");
                if(profile.getName()!=null) map.put("name",profile.getName());
                UUID id=profile.getId();
                if(id!=null) {
                    var buf=ByteBuffer.allocate(16).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits());
                    int[] ints=new int[4]; buf.flip().asIntBuffer().get(ints);
                    map.put("id",ints);
                }
                List<Object> props=new ArrayList<>();
                for(var prop:profile.getProperties()) {
                    Map<String,String> p=new HashMap<>();
                    p.put("name",prop.getName()); p.put("value",prop.getValue());
                    if(prop.getSignature()!=null) p.put("signature",prop.getSignature());
                    props.add(p);
                }
                map.put("properties",props);
            }
        }
        try {
            List<Integer> raw=new ArrayList<>();
            for(byte b:Nbt.encode(nbt,named)) raw.add(Byte.toUnsignedInt(b));
            boolean done=b(at.request("setnbt",raw));
            keep(at,state);
            return done;
        } catch(IOException invalid) { return false; }
    }
    private static Object component(Component c) {
        Object value=JSON.fromJson(json(c),Object.class);
        return value instanceof String ? Map.of("text",value) : normalize(value);
    }
    private static Object normalize(Object value) {
        if(value instanceof Boolean b) return (byte)(b?1:0);
        if(value instanceof Map<?,?> map) {
            Map<String,Object> out=new LinkedHashMap<>();
            map.forEach((k,v)->out.put(k.toString(),normalize(v)));
            return out;
        }
        if(value instanceof List<?> list) return list.stream().map(NStates::normalize).toList();
        return value;
    }
}
