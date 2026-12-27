package ROOT.nms.v26_4;

import ROOT.AxPlugin;
import java.util.*;
import nativehost.Packets;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;

final class Windows implements Listener {
    private final Map<Inventory,Map<UUID,Packets.Menu>> open = new IdentityHashMap<>();
    private final AxPlugin plugin;
    Windows(AxPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
    }
    private boolean handles(Inventory inv) {
        var holder = inv.getHolder();
        if (holder != null) return holder.getClass().getName().equals("com.artillexstudios.axtrade.libs.gui.guis.StorageGui");
        if (!plugin.getName().equalsIgnoreCase("AxGraves")) return false;
        // The common adapter is compiled against just one of the two plugin jars.
        try {
            var graves = (Iterable<?>)Class.forName("com.artillexstudios.axgraves.grave.SpawnedGraves").getMethod("getGraves").invoke(null);
            for (var grave : graves) if (grave.getClass().getMethod("getGui").invoke(grave) == inv) return true;
        } catch (ReflectiveOperationException e) { plugin.getLogger().warning(e.toString()); }
        return false;
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void opened(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p && handles(e.getInventory()))
            open.computeIfAbsent(e.getInventory(),x -> new HashMap<>()).put(p.getUniqueId(),new Packets.Menu(plugin,p,e.getInventory()));
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void clicked(InventoryClickEvent e) {
        var viewers = open.get(e.getInventory());
        if (viewers == null) return;
        var menu = viewers.get(e.getWhoClicked().getUniqueId());
        if (menu == null) return;
        boolean trade = e.getInventory().getHolder()!=null;
        // Only the first empty slot has been checked by the trade GUI on shift-click.
        int first = e.getInventory().firstEmpty();
        menu.click(e,(slot,item) -> !trade || !e.isShiftClick() || item==null || slot==first);
    }
    @EventHandler public void closed(InventoryCloseEvent e) {
        var viewers = open.get(e.getInventory());
        if (viewers == null) return;
        var menu = viewers.remove(e.getPlayer().getUniqueId());
        if (menu != null) menu.close();
        if (viewers.isEmpty()) open.remove(e.getInventory());
    }
}
