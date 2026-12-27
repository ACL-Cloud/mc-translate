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
            case 19 -> {
                int n=w.v(inner==null ? 0 : 1+(Integer)inner);
                yield n==0 ? Optional.empty() : Optional.of(n-1);
            }
            case 20 -> EnumWrappers.EntityPose.fromNms(w.v(r ? 0 : x instanceof Enum<?> e ? e.ordinal() : (Integer)x));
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
}
