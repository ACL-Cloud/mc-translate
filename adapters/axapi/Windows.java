package ROOT.axapi.nms.v26_4;

import ROOT.axapi.AxPlugin;
import ROOT.axapi.config.Config;
import java.util.*;
import nativehost.Packets;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

final class Windows implements Listener {
    private record Window(Inventory top,Packets.Menu menu,BitSet tradeSlots) {}
    private final Map<UUID,Window> open = new HashMap<>();
    private final Map<InventoryClickEvent,ItemStack> masked = new IdentityHashMap<>();
    private final AxPlugin plugin;
    private java.lang.reflect.Method blacklist;
    Windows(AxPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
    }

    // Only one plugin's classes are available when compiling the shared adapter.
    private boolean grave(Inventory inv) throws ReflectiveOperationException {
        if (inv.getHolder()!=null || !plugin.getName().equalsIgnoreCase("AxGraves")) return false;
        var graves = (Iterable<?>)Class.forName("com.artillexstudios.axgraves.grave.SpawnedGraves").getMethod("getGraves").invoke(null);
        for (var grave : graves) if (grave.getClass().getMethod("getGui").invoke(grave)==inv) return true;
        return false;
    }
    private BitSet slots(Inventory inv) throws ReflectiveOperationException {
        if (!plugin.getName().equalsIgnoreCase("AxTrade") || inv.getHolder()==null
            || !inv.getHolder().getClass().getName().equals("com.artillexstudios.axtrade.libs.gui.guis.StorageGui")) return null;
        if (blacklist==null) blacklist = Class.forName("com.artillexstudios.axtrade.utils.BlacklistUtils")
            .getMethod("isBlacklisted",ItemStack.class);
        var config = (Config)plugin.getClass().getField("GUIS").get(null);
        BitSet allowed = new BitSet(inv.getSize());
        var ranges = config.getStringList("own-slots");
        if (ranges.isEmpty()) allowed.set(config.getInt("own-slots"));
        for (Object range : ranges) {
            String[] ends = range.toString().trim().split("\\s*-\\s*",2);
            int start = Integer.parseInt(ends[0]), end = Integer.parseInt(ends[ends.length-1]);
            if (start>=0 && start<=end && end<inv.getSize()) allowed.set(start,end+1);
        }
        return allowed;
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true)
    public void opened(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        Inventory top = e.getInventory();
        try {
            BitSet allowed = slots(top);
            if (allowed!=null || grave(top)) open.put(p.getUniqueId(),new Window(top,new Packets.Menu(plugin,p,top),allowed));
        } catch (ReflectiveOperationException | IllegalArgumentException ex) {
            plugin.getLogger().warning(ex.toString());
        }
    }
    @EventHandler(priority=EventPriority.LOWEST)
    public void prepare(InventoryClickEvent e) {
        var window = open.get(e.getWhoClicked().getUniqueId());
        int raw = e.getRawSlot();
        if (window==null || window.top!=e.getInventory() || window.tradeSlots==null || raw<0 || raw>=window.top.getSize()
            || window.tradeSlots.get(raw) || e.getCursor()==null || e.getCursor().isEmpty()) return;
        // The trade GUI returns a live cursor on control clicks. Bukkit here exposes a copy.
        masked.put(e,e.getCursor().clone());
        e.getWhoClicked().setItemOnCursor(null);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void clicked(InventoryClickEvent e) {
        ItemStack cursor = masked.remove(e);
        var window = open.get(e.getWhoClicked().getUniqueId());
        if (window==null || window.top!=e.getInventory()) return;
        if (cursor!=null) e.getWhoClicked().setItemOnCursor(cursor);
        window.menu.click(e,(slot,item) -> {
            if (window.tradeSlots==null) return true;
            if (!window.tradeSlots.get(slot)) return false;
            if (item==null || item.isEmpty()) return true;
            try { return !Boolean.TRUE.equals(blacklist.invoke(null,item)); }
            catch (ReflectiveOperationException ex) { plugin.getLogger().warning(ex.toString()); return false; }
        });
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        var window = open.remove(e.getPlayer().getUniqueId());
        if (window!=null) window.menu.close();
    }
    @EventHandler public void disable(PluginDisableEvent e) {
        if (e.getPlugin()!=plugin) return;
        for (var window : List.copyOf(open.values())) window.menu.close();
        open.clear();
        masked.clear();
    }
    @EventHandler public void closed(InventoryCloseEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        var window = open.get(id);
        if (window!=null && window.top==e.getInventory()) {
            open.remove(id);
            window.menu.close();
        }
    }
}
