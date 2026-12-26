package nativehost;

import io.netty.buffer.ByteBuf;
import org.bukkit.inventory.ItemStack;

/** Items in the format of the packets. */
public final class Items {
    private Items() {}

    public static void write(ByteBuf b, ItemStack s) {
        if (s == null || s.isEmpty()) { b.writeByte(0); return; }
        b.writeBytes((byte[]) Host.call("item.write", Convert.item(s)));
    }

    public static ItemStack read(ByteBuf b) {
        java.util.List<Object> r = Convert.list(Host.call("item.read", Net.bytes(b)));
        b.skipBytes(((Number) r.get(0)).intValue());
        return Convert.item(r.get(1));
    }
}
