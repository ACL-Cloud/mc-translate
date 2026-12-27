package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetEquipmentPacket;
import nativehost.Packets;
import de.oliver.fancysitula.api.utils.FS_EquipmentSlot;
import java.util.*;
import org.bukkit.inventory.ItemStack;

public final class ClientboundSetEquipmentPacketImpl extends FS_ClientboundSetEquipmentPacket {
    public ClientboundSetEquipmentPacketImpl(int id, Map<FS_EquipmentSlot, ItemStack> slots) { super(id, slots); }

    @Override public Object createPacket() {
        Map<Integer,ItemStack> items = new LinkedHashMap<>();
        equipment.forEach((slot,item) -> items.put(slot.ordinal(),item));
        return items.isEmpty() ? null : Packets.equipment(entityId,items);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        if (createPacket() instanceof byte[] bytes) Packets.send(player.getBukkitPlayer(),bytes);
    }
}
