import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.List;

/** Exercises events, tasks, items and menus; every line it prints is compared with the reference server. */
public class Watcher extends JavaPlugin implements Listener {
    private Inventory menu;

    @Override public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        new BukkitRunnable() { @Override public void run() { getLogger().info("later " + Bukkit.isPrimaryThread()); } }.runTaskLater(this, 20);
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            boolean main = Bukkit.isPrimaryThread();
            Bukkit.getScheduler().runTask(this, () -> getLogger().info("async " + main + " back " + Bukkit.isPrimaryThread()));
        });
    }

    @EventHandler public void join(PlayerJoinEvent e) {
        e.setJoinMessage("§e[+] " + e.getPlayer().getName() + " §7(" + Bukkit.getOnlinePlayers().size() + ")");
        e.getPlayer().sendMessage("§bWelcome " + e.getPlayer().getName() + ", mode " + e.getPlayer().getGameMode() + ", health " + e.getPlayer().getHealth());
    }
    @EventHandler public void quit(PlayerQuitEvent e) { e.setQuitMessage("§c[-] " + e.getPlayer().getName()); }
    @EventHandler public void chat(AsyncPlayerChatEvent e) {
        if (e.getMessage().contains("forbidden")) { e.setCancelled(true); e.getPlayer().sendMessage("§cNo."); return; }
        e.setMessage(e.getMessage().replace("rust", "RUST"));
        e.setFormat("§8<§f%1$s§8>§r %2$s");
    }
    @EventHandler public void before(PlayerCommandPreprocessEvent e) {
        if (e.getMessage().equalsIgnoreCase("/blocked")) { e.setCancelled(true); e.getPlayer().sendMessage("blocked by plugin"); }
        if (e.getMessage().equalsIgnoreCase("/greet")) e.setMessage("/watch hello");
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true) public void broken(BlockBreakEvent e) {
        Material m = e.getBlock().getType();
        e.getPlayer().sendMessage("broke " + m + " at " + e.getBlock().getY() + " in " + e.getBlock().getWorld().getName());
        if (m == Material.GOLD_BLOCK) { e.setCancelled(true); e.getPlayer().sendMessage("gold is protected"); }
    }
    @EventHandler public void placed(BlockPlaceEvent e) {
        e.getPlayer().sendMessage("placed " + e.getBlockPlaced().getType() + " with " + e.getItemInHand().getType());
        if (e.getBlockPlaced().getType() == Material.TNT) e.setCancelled(true);
    }
    @EventHandler public void tp(PlayerTeleportEvent e) { e.getPlayer().sendMessage("teleport " + e.getCause() + " to " + e.getTo().getBlockX()); }
    @EventHandler public void hurt(EntityDamageEvent e) { if (e.getEntity() instanceof Player p) p.sendMessage("damage " + e.getCause()); }
    @EventHandler public void dead(PlayerDeathEvent e) { e.setDeathMessage("§4" + e.getEntity().getName() + " is gone"); }
    @EventHandler public void click(InventoryClickEvent e) {
        if (e.getView().getTopInventory() != menu) return;
        e.setCancelled(true);
        e.getWhoClicked().sendMessage("clicked slot " + e.getRawSlot() + " " + (e.getCurrentItem() == null ? "nothing" : e.getCurrentItem().getType()));
        if (e.getRawSlot() == 4) e.getWhoClicked().closeInventory();
    }
    @EventHandler public void closed(InventoryCloseEvent e) { if (e.getInventory() == menu) e.getPlayer().sendMessage("menu closed"); }

    @Override public boolean onCommand(org.bukkit.command.CommandSender s, org.bukkit.command.Command c, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("players only"); return true; }
        switch (a.length == 0 ? "" : a[0]) {
            case "hello" -> p.sendMessage("hello from /" + label);
            case "give" -> {
                ItemStack i = new ItemStack(Material.DIAMOND_SWORD);
                ItemMeta m = i.getItemMeta();
                m.setDisplayName("§6Blade");
                m.setLore(List.of("§7line one", "§7line two"));
                i.setItemMeta(m);
                p.getInventory().addItem(i, new ItemStack(Material.TORCH, 5));
                p.sendMessage("hand " + p.getInventory().getItemInMainHand().getType() + " torches " + p.getInventory().contains(Material.TORCH, 5));
            }
            case "hold" -> {
                ItemStack i = p.getInventory().getItemInMainHand();
                p.sendMessage("holding " + i.getType() + "x" + i.getAmount() + " " + (i.hasItemMeta() ? i.getItemMeta().getDisplayName() + i.getItemMeta().getLore() : "plain"));
            }
            case "up" -> { Location l = p.getLocation(); l.add(0, 10, 0); p.setAllowFlight(true); p.sendMessage("moved " + p.teleport(l)); }
            case "menu" -> {
                menu = Bukkit.createInventory(null, 9, "§1Menu");
                menu.setItem(0, new ItemStack(Material.EMERALD));
                menu.setItem(4, new ItemStack(Material.BARRIER));
                p.openInventory(menu);
            }
            case "gold" -> { p.getLocation().add(2, 0, 0).getBlock().setType(Material.GOLD_BLOCK); p.sendMessage("block " + p.getLocation().add(2, 0, 0).getBlock().getType()); }
            case "stats" -> p.sendMessage("food " + p.getFoodLevel() + " level " + p.getLevel() + " op " + p.isOp() + " fly " + p.getAllowFlight() + " locale " + p.getLocale());
            case "boom" -> throw new IllegalStateException("on purpose");
            case "loop" -> { while (true) Thread.onSpinWait(); }
            default -> { return false; }
        }
        return true;
    }
    @Override public List<String> onTabComplete(org.bukkit.command.CommandSender s, org.bukkit.command.Command c, String label, String[] a) {
        return a.length == 1 ? List.of("hello", "give", "hold", "menu", "stats", "up").stream().filter(x -> x.startsWith(a[0])).toList() : List.of();
    }
}
