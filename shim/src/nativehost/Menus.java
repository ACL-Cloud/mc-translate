package nativehost;

import static nativehost.Convert.*;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

/** Chest menus made by plugins: the content lives here, the server shows it and reports clicks. */
final class Menus {
    static final class Open {
        Inventory inv;
        InventoryView view;
        List<Object> sent;
    }

    private Menus() {}

    static InventoryView open(NPlayer p, Inventory inv) {
        if (inv instanceof NInventory) throw new UnsupportedOperationException("Opening the inventory of another player is not supported");
        close(p, false);
        InventoryView v = p.baseOpen(inv);
        if (v == null || v.getTopInventory() != inv) return v;
        Open o = new Open();
        o.inv = inv;
        o.view = v;
        o.sent = items(inv);
        p.menu = o;
        Host.call("p.gui", p.getUniqueId().toString(), inv.getSize(), json(v.title()), o.sent);
        return v;
    }

    static List<Object> items(Inventory inv) {
        List<Object> l = new ArrayList<>();
        for (ItemStack s : inv.getContents()) l.add(item(s));
        return l;
    }

    static void close(NPlayer p, boolean tell) {
        if (p.menu == null) {
            if (tell) Host.call("p.closegui", p.getUniqueId().toString());
            return;
        }
        p.menu = null;
        p.baseClose();
        if (tell) Host.call("p.closegui", p.getUniqueId().toString());
    }

    /** Sends the slots a plugin changed while the menu was open. */
    static void refresh() {
        for (var x : Host.server.getOnlinePlayers()) {
            NPlayer p = (NPlayer) x;
            Open o = p.menu;
            if (o == null) continue;
            List<Object> now = items(o.inv);
            for (int i = 0; i < now.size(); i++) {
                if (!java.util.Objects.equals(now.get(i), o.sent.get(i))) Host.cast("p.guiset", p.getUniqueId().toString(), i, now.get(i));
            }
            o.sent = now;
        }
    }

    /** @return true when the click must be refused by the server. */
    static boolean click(NPlayer p, String type, int raw, int button) {
        Open o = p.menu;
        if (o == null) return false;
        ClickType ct;
        try { ct = ClickType.valueOf(type); } catch (IllegalArgumentException e) { ct = ClickType.UNKNOWN; }
        InventoryType.SlotType st = raw < 0 ? InventoryType.SlotType.OUTSIDE : InventoryType.SlotType.CONTAINER;
        InventoryClickEvent e = new InventoryClickEvent(o.view, st, raw, ct, ct.isShiftClick() ? InventoryAction.MOVE_TO_OTHER_INVENTORY : InventoryAction.PICKUP_ALL, button);
        Host.server.getPluginManager().callEvent(e);
        return e.isCancelled();
    }
}
