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
