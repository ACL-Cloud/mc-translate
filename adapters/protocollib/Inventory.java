package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.ItemSlot;
import java.util.*;
import org.bukkit.inventory.ItemStack;

class ClientboundSetEquipmentPacket implements Frame {
    public int id;
    public List<Pair<ItemSlot,ItemStack>> equipment=new ArrayList<>();
    public void transfer(Wire w) {
        id=w.v(id);
        if (w.read) {
            int slot;
            do {
                slot=w.u(0);
                equipment.add(new Pair<>(ItemSlot.values()[slot&127],w.item(null)));
            } while (slot>=128);
        } else {
            if (equipment.isEmpty()) throw new IllegalArgumentException("Empty equipment");
            int n=equipment.size();
            for (var pair:equipment) {
                w.u(pair.getFirst().ordinal() | (--n>0 ? 128 : 0));
                w.item(pair.getSecond());
            }
        }
    }
}
class ClientboundOpenScreenPacket implements Frame {
    public int id,menu;
    public WrappedChatComponent title;
    public void transfer(Wire w) { id=w.v(id); menu=w.v(menu); title=w.text(title); }
}
class ClientboundContainerSetContentPacket implements Frame {
    public int id,state;
    public List<ItemStack> slots=new ArrayList<>();
    public ItemStack carried;
    public void transfer(Wire w) {
        id=w.v(id); state=w.v(state); int n=w.count(slots.size());
        for (int i=0;i<n;i++) if (w.read) slots.add(w.item(null)); else w.item(slots.get(i));
        carried=w.item(carried);
    }
}
class ClientboundContainerSetSlotPacket implements Frame {
    public int id,state,slot;
    public ItemStack item;
    public void transfer(Wire w) { id=w.v(id); state=w.v(state); slot=w.s((short)slot); item=w.item(item); }
}
class ClientboundContainerClosePacket implements Frame {
    public int id;
    public void transfer(Wire w) { id=w.v(id); }
}
class ServerboundContainerClosePacket extends ClientboundContainerClosePacket {}
class ClientboundBlockUpdatePacket implements Frame {
    public BlockPosition position=BlockPosition.ORIGIN;
    public WrappedBlockData state;
    public void transfer(Wire w) { position=w.pos(position); state=w.block(state); }
}
class ClientboundOpenSignEditorPacket implements Frame {
    public BlockPosition position=BlockPosition.ORIGIN;
    public boolean front;
    public void transfer(Wire w) { position=w.pos(position); front=w.flag(front); }
}
class ServerboundSignUpdatePacket implements Frame {
    public BlockPosition position=BlockPosition.ORIGIN;
    public String[] lines={"","","",""};
    public boolean front;
    public void transfer(Wire w) {
        position=w.pos(position);
        for (int i=0;i<4;i++) lines[i]=w.str(lines[i]);
        front=w.v(front?1:0)==1;
    }
}
class ServerboundSetCarriedItemPacket implements Frame {
    public int slot;
    public void transfer(Wire w) { slot=w.s((short)slot); }
}
class ServerboundSetCreativeModeSlotPacket implements Frame {
    public int slot;
    public ItemStack item;
    public void transfer(Wire w) {
        slot=w.s((short)slot);
        // Creative component payloads carry individual lengths, unlike normal stacks.
        if (w.read) {
            ByteBufView.requirePlain(w);
        } else if (item!=null && item.hasItemMeta()) throw new IllegalArgumentException("Creative components require lengths");
        item=w.item(item);
    }
    private static class ByteBufView {
        static void requirePlain(Wire w) {
            int start=w.b.readerIndex();
            if (w.v(0)>0) { w.v(0); if (w.v(0)!=0) throw new IllegalArgumentException("Creative components require lengths"); }
            w.b.readerIndex(start);
        }
    }
}
class ServerboundContainerClickPacket implements Frame {
    public int id,state;
    public short slot;
    public byte button;
    public int mode;
    public Map<Short,Stack> changes=new LinkedHashMap<>();
    public Stack carried;
    record Stack(int id,int count,Map<Integer,Integer> added,List<Integer> removed) {}
    private Stack stack(Wire w,Stack stack) {
        if (!w.flag(stack!=null)) return null;
        if (w.read) {
            Stack value=new Stack(w.v(0),w.v(0),new LinkedHashMap<>(),new ArrayList<>());
            for (int i=w.count(0);i>0;i--) value.added.put(w.v(0),w.i(0));
            ClientboundRemoveEntitiesPacket.ids(w,value.removed); return value;
        }
        w.v(stack.id); w.v(stack.count); w.count(stack.added.size());
        stack.added.forEach((key,value)->{ w.v(key); w.i(value); });
        ClientboundRemoveEntitiesPacket.ids(w,stack.removed); return stack;
    }
    public void transfer(Wire w) {
        id=w.v(id); state=w.v(state); slot=w.s(slot); button=w.octet(button); mode=w.v(mode);
        int n=w.count(changes.size());
        if (w.read) for (int i=0;i<n;i++) changes.put(w.s((short)0),stack(w,null));
        else changes.forEach((key,value)->{ w.s(key); stack(w,value); });
        carried=stack(w,carried);
    }
}
class ClientboundSectionBlocksUpdatePacket implements Frame {
    public BlockPosition section=BlockPosition.ORIGIN;
    public short[] positions=new short[0];
    public WrappedBlockData[] states=new WrappedBlockData[0];
    public void transfer(Wire w) {
        long packed=w.l((long)section.getX()<<42 | ((long)section.getZ()&0x3fffff)<<20 | section.getY()&0xfffff);
        if (w.read) section=new BlockPosition((int)(packed>>42),(int)(packed<<44>>44),(int)(packed<<22>>42));
        int n=w.count(positions.length);
        if (w.read) { positions=new short[n]; states=new WrappedBlockData[n]; }
        for (int i=0;i<n;i++) {
            if (w.read) {
                long change=w.variableLong(0); positions[i]=(short)(change&4095);
                states[i]=WrappedBlockData.fromHandle(new net.minecraft.world.level.block.state.BlockState((int)(change>>>12)));
            } else w.variableLong((long)((net.minecraft.world.level.block.state.BlockState)states[i].getHandle()).id()<<12 | positions[i]&4095);
        }
    }
}
