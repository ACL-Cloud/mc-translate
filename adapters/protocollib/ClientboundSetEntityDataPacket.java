package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.WrappedDataWatcher.Registry;
import java.util.*;
import org.bukkit.inventory.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ClientboundSetEntityDataPacket implements Frame {
    public int id;
    public List<WrappedDataValue> values=new ArrayList<>();
    public void transfer(Wire w) {
        id=w.v(id);
        if (w.read) {
            for (int index;(index=w.u(0))!=255;) {
                int type=w.v(0);
                values.add(new WrappedDataValue(index,Registry.fromHandle(type),value(w,type,null)));
            }
        } else {
            for (WrappedDataValue v:values) {
                if (v.getIndex()<0 || v.getIndex()>=255) throw new IllegalArgumentException("Invalid metadata index");
                w.u(v.getIndex()); int type=w.v((Integer)v.getSerializer().getHandle());
                value(w,type,v.getValue());
            }
            w.u(255);
        }
    }
    private static Object value(Wire w,int type,Object x) {
        boolean r=w.read;
        Object inner=x instanceof Optional<?> o ? o.orElse(null) : x;
        return switch(type) {
            case 0 -> w.octet(r ? 0 : (Byte)x);
            case 1 -> w.v(r ? 0 : (Integer)x);
            case 2 -> w.variableLong(r ? 0 : (Long)x);
            case 3 -> w.f(r ? 0 : (Float)x);
            case 4 -> w.str((String)x);
            case 5 -> w.text((WrappedChatComponent)x);
            case 6 -> Optional.ofNullable(w.optional((WrappedChatComponent)inner));
            case 7 -> w.item((ItemStack)x);
            case 8 -> w.flag(!r && (Boolean)x);
            case 9 -> {
                Vector3F a=r ? new Vector3F() : (Vector3F)x;
                yield new Vector3F(w.f(a.getX()),w.f(a.getY()),w.f(a.getZ()));
            }
            case 10 -> w.pos((BlockPosition)x);
            case 11 -> w.flag(inner!=null) ? Optional.of(w.pos((BlockPosition)inner)) : Optional.empty();
            case 12 -> EnumWrappers.Direction.values()[w.v(r ? 0 : ((EnumWrappers.Direction)x).ordinal())];
            case 13 -> w.flag(inner!=null) ? Optional.of(w.uuid((UUID)inner)) : Optional.empty();
            case 14 -> w.block((WrappedBlockData)x);
            case 15 -> {
                WrappedBlockData block=w.block((WrappedBlockData)inner);
                yield block==null || ((net.minecraft.world.level.block.state.BlockState)block.getHandle()).id()==0 ? Optional.empty() : Optional.of(block);
            }
            case 16 -> ClientboundLevelParticlesPacket.particle(w,(WrappedParticle<?>)x);
            case 17 -> {
                List<WrappedParticle<?>> particles=new ArrayList<>();
                if (r) for (int n=w.count(0);n>0;n--) particles.add(ClientboundLevelParticlesPacket.particle(w,null));
                else {
                    List<?> items=(List<?>)x; w.count(items.size());
                    for (Object item:items) ClientboundLevelParticlesPacket.particle(w,(WrappedParticle<?>)item);
                }
                yield particles;
            }
            case 18 -> {
                WrappedVillagerData data=(WrappedVillagerData)x;
                int biome=w.v(r?0:data.getType().ordinal()),job=w.v(r?0:data.getProfession().ordinal());
                yield WrappedVillagerData.fromValues(WrappedVillagerData.Type.values()[biome],
                    WrappedVillagerData.Profession.values()[job],w.v(r?0:data.getLevel()));
            }
            case 19 -> {
                int n=w.v(inner==null ? 0 : 1+(Integer)inner);
                yield n==0 ? Optional.empty() : Optional.of(n-1);
            }
            case 20 -> EnumWrappers.EntityPose.fromNms(w.v(r ? 0 : x instanceof Enum<?> e ? e.ordinal() : (Integer)x));
            case 21,22,23,24,25,26,27,28,29,30,31,32,34,35,36,37,38,42,43 -> w.v(r ? 0 : (Integer)x);
            case 33 -> {
                if (!w.flag(inner!=null)) yield Optional.empty();
                var global=(Global)inner;
                yield Optional.of(new Global(w.str(r ? null : global.dimension),w.pos(r ? null : global.position)));
            }
            case 41 -> profile(w,(WrappedGameProfile)x);
            case 39 -> {
                Vector3f a=r ? new Vector3f() : (Vector3f)x;
                yield new Vector3f(w.f(a.x),w.f(a.y),w.f(a.z));
            }
            case 40 -> {
                Quaternionf q=r ? new Quaternionf() : (Quaternionf)x;
                yield new Quaternionf(w.f(q.x),w.f(q.y),w.f(q.z),w.f(q.w));
            }
            default -> throw new IllegalArgumentException("Unsupported metadata serializer "+type);
        };
    }

    private record Global(String dimension,BlockPosition position) {}
    private static class Appearance extends WrappedGameProfile {
        boolean complete,named,identified;
        String skin,cape,elytra;
        Boolean slim;
        Appearance(UUID id,String name) {
            super(id==null ? new UUID(0,0) : id,name==null ? "" : name);
            named=name!=null; identified=id!=null;
        }
    }
    private static WrappedGameProfile profile(Wire w,WrappedGameProfile profile) {
        Appearance extra=profile instanceof Appearance a ? a : null;
        boolean complete=w.flag(extra==null || extra.complete);
        UUID id=null;
        String name=null;
        if (complete) {
            id=w.uuid(w.read ? null : profile.getUUID());
            name=w.str(w.read ? null : profile.getName());
        } else {
            if (w.flag(!w.read && extra.named)) name=w.str(w.read ? null : profile.getName());
            if (w.flag(!w.read && extra.identified)) id=w.uuid(w.read ? null : profile.getUUID());
        }
        if (w.read) { extra=new Appearance(id,name); extra.complete=complete; profile=extra; }
        w.properties(profile);
        if (extra==null) w.b.writeZero(4);
        else {
            extra.skin=w.optionalString(extra.skin); extra.cape=w.optionalString(extra.cape);
            extra.elytra=w.optionalString(extra.elytra);
            extra.slim=w.flag(extra.slim!=null) ? w.flag(!w.read && extra.slim) : null;
        }
        return profile;
    }
}
