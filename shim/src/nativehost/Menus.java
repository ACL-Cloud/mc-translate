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

/** Menus opened by plugins: the content lives here, the server shows it, reports clicks and what players put or took. */
final class Menus {
    static final class Open {
        Inventory inv;
        InventoryView view;
        List<Object> sent;
    }

    private Menus() {}

    static InventoryView open(NPlayer p, Inventory inv) {
        close(p, false);
        return show(p, inv, p.baseOpen(inv));
    }

    static void open(NPlayer p, InventoryView view) {
        close(p, false);
        show(p, view.getTopInventory(), p.baseOpen(view));
    }

    private static InventoryView show(NPlayer p, Inventory inv, InventoryView v) {
        if (v == null || v.getTopInventory() != inv) return v;
        Open o = new Open();
        o.inv = inv;
        o.view = v;
        o.sent = items(inv);
        p.menu = o;
        Host.call("p.gui", p.getUniqueId().toString(), inv.getType() == InventoryType.PLAYER ? "36" : inv.getType() == InventoryType.CHEST || inv.getType() == InventoryType.ENDER_CHEST ? "" + inv.getSize() : inv.getType().name(), json(v.title()), o.sent, EntityNbt.offers(inv));
        return v;
    }

    static List<Object> items(Inventory inv) {
        List<Object> l = new ArrayList<>();
        ItemStack[] all = inv.getContents();
        // The menu showing a player's inventory has the 36 slots a chest can have.
        for (int n = 0; n < (inv.getType() == InventoryType.PLAYER ? 36 : all.length); n++) l.add(item(all[n]));
        return l;
    }

    /** Takes over what the player moved in the menu since last time. */
    static void pull(NPlayer p, Object content) {
        Open o = p.menu;
        if (o == null || content == null) return;
        List<Object> now = list(content), mine = items(o.inv);
        for (int n = 0; n < now.size() && n < o.sent.size(); n++) {
            if (java.util.Objects.equals(now.get(n), o.sent.get(n))) continue;
            // A plugin that changed the same slot meanwhile wins, its item is sent by refresh.
            if (java.util.Objects.equals(mine.get(n), o.sent.get(n))) o.inv.setItem(n, item(now.get(n)));
            o.sent.set(n, now.get(n));
        }
    }

    static void close(NPlayer p, boolean tell) {
        tell &= p.isOnline(); // plugins also close menus while they stop, when nobody is left
        if (tell && p.menu != null) pull(p, Host.call("p.guiall", p.getUniqueId().toString()));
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
    static boolean click(NPlayer p, String type, int raw, int button, Object content, Object cursor) {
        pull(p, content);
        Open o = p.menu;
        if (o == null) return false;
        ClickType ct;
        try { ct = ClickType.valueOf(type); } catch (IllegalArgumentException e) { ct = ClickType.UNKNOWN; }
        InventoryType.SlotType st = o.view.getSlotType(raw);
        InventoryClickEvent e = new InventoryClickEvent(o.view, st, raw, ct, ct.isShiftClick() ? InventoryAction.MOVE_TO_OTHER_INVENTORY : InventoryAction.PICKUP_ALL, button);
        ItemStack held = cursor == null ? ItemStack.empty() : item(cursor), before = held.clone();
        p.clicking(held);
        try { Host.server.getPluginManager().callEvent(e); }
        finally {
            ItemStack now = p.getItemOnCursor();
            p.clicking(null);
            // The server finishes this click first.
            if (!now.equals(before)) Host.later(() -> p.setItemOnCursor(now));
        }
        return e.isCancelled();
    }
}
