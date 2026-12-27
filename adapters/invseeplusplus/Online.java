package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.*;
import com.janboerman.invsee.spigot.api.placeholder.PlaceholderPalette;
import com.janboerman.invsee.spigot.api.response.*;
import com.janboerman.invsee.spigot.api.template.*;
import com.janboerman.invsee.spigot.internal.InvseePlatform;
import com.janboerman.invsee.spigot.internal.OpenSpectatorsCache;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import nativehost.Packets;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

final class Online implements InvseePlatform, Listener {
    private final Plugin plugin;
    private final OpenSpectatorsCache cache;
    private record Session(Player viewer,MirrorInventory<?> mirror,Packets.Menu menu) {}
    private final Map<UUID,Session> sessions = new HashMap<>();
    Online(Plugin plugin,OpenSpectatorsCache cache) {
        this.cache = cache;
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this,plugin);
        plugin.getServer().getScheduler().runTaskTimer(plugin,() -> {
            for (var s : List.copyOf(sessions.values())) {
                if (!s.viewer.isOnline() || s.viewer.getOpenInventory().getTopInventory()!=s.mirror.display) finish(s);
                else if (!current(s.mirror)) s.viewer.closeInventory();
                else s.mirror.refresh();
            }
        },1L,2L);
    }
    public PlaceholderPalette getPlaceholderPalette(String theme) {
        if ("empty".equalsIgnoreCase(theme)) return PlaceholderPalette.empty();
        return new Palette("icons".equalsIgnoreCase(theme));
    }
    public CreationOptions<PlayerInventorySlot> defaultInventoryCreationOptions(Plugin plugin) {
        return InvseePlatform.super.defaultInventoryCreationOptions(plugin).withPlaceholderPalette(new Palette(false));
    }
    private boolean current(MirrorInventory<?> inv) {
        return plugin.getServer().getPlayer(inv.getSpectatedPlayerId()) == inv.target;
    }
    private boolean persist(MirrorInventory<?> inv) {
        if (inv.stored==null) return current(inv);
        try {
            inv.stored.save();
            return true;
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().severe("Cannot save inventory for " + inv.getSpectatedPlayerId() + ": " + e);
            return false;
        }
    }
    private void finish(Session s) {
        if (!sessions.remove(s.viewer.getUniqueId(),s)) return;
        try {
            var data = s.mirror.stored;
            if (data!=null) {
                if (!persist(s.mirror)) s.viewer.sendMessage("InvSee++: inventory changes could not be saved.");
                else if (sessions.values().stream().noneMatch(other -> other.mirror.stored==data)) data.closed = true;
            }
        } finally {
            s.menu.close();
        }
    }
    @EventHandler(priority=EventPriority.LOWEST) public void join(org.bukkit.event.player.PlayerJoinEvent e) {
        for (var s : List.copyOf(sessions.values())) {
            if (s.mirror.stored!=null && s.mirror.stored.id.equals(e.getPlayer().getUniqueId())) {
                finish(s);
                s.viewer.closeInventory();
            }
        }
    }
    @EventHandler public void disable(org.bukkit.event.server.PluginDisableEvent e) {
        if (e.getPlugin()!=plugin) return;
        for (var s : List.copyOf(sessions.values())) {
            finish(s);
            if (s.viewer.getOpenInventory().getTopInventory()==s.mirror.display) s.viewer.closeInventory();
        }
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        for (var s : List.copyOf(sessions.values())) {
            if (s.viewer == e.getPlayer()) finish(s);
            else if (s.mirror.target == e.getPlayer()) s.viewer.closeInventory();
        }
    }
    @EventHandler public void close(InventoryCloseEvent e) {
        var s = sessions.get(e.getPlayer().getUniqueId());
        if (s!=null && s.mirror.display==e.getInventory()) finish(s);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void drag(InventoryDragEvent e) {
        var s = sessions.get(e.getWhoClicked().getUniqueId());
        if (s!=null && e.getInventory()==s.mirror.display) e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void click(InventoryClickEvent e) {
        var s = sessions.get(e.getWhoClicked().getUniqueId());
        if (s==null || s.mirror.display!=e.getInventory()) return;
        String permission = s.mirror instanceof MirrorInventory.Main ? "invseeplusplus.invsee.edit" : "invseeplusplus.endersee.edit";
        if (!s.viewer.hasPermission(permission) || !current(s.mirror) || s.viewer==s.mirror.target && s.mirror instanceof MirrorInventory.Main) {
            e.setCancelled(true);
            return;
        }
        var previous = s.mirror.display.getContents().clone();
        s.mirror.refresh();
        var before = s.mirror.display.getContents().clone();
        if (!Arrays.equals(previous,before)) { e.setCancelled(true); return; }
        // The menu must never see a decorative stack, including during shift and number-key clicks.
        var real = s.mirror.stripMarkers();
        try {
            s.menu.click(e,s.mirror::accepts);
            s.mirror.commit(real);
        } finally {
            s.mirror.refresh();
        }
        for (var other : sessions.values()) if (other.mirror.source==s.mirror.source) other.mirror.refresh();
    }
    private boolean show(Player viewer,MirrorInventory<?> mirror) {
        if (!current(mirror)) return false;
        mirror.refresh();
        var view = viewer.openInventory(mirror.display);
        if (view==null || view.getTopInventory()!=mirror.display) return false;
        sessions.put(viewer.getUniqueId(),new Session(viewer,mirror,new Packets.Menu(plugin,viewer,mirror.display)));
        return true;
    }
    public MainSpectatorInventory spectateInventory(HumanEntity target,CreationOptions<PlayerInventorySlot> options) {
        return new MirrorInventory.Main(target,options);
    }
    public EnderSpectatorInventory spectateEnderChest(HumanEntity target,CreationOptions<EnderChestSlot> options) {
        return new MirrorInventory.Ender(target,options);
    }
    public OpenResponse<MainSpectatorInventoryView> openMainSpectatorInventory(Player p,MainSpectatorInventory inv,CreationOptions<PlayerInventorySlot> options) {
        if (!(inv instanceof MirrorInventory.Main main)) return OpenResponse.closed(NotOpenedReason.generic());
        if (!current(main) || main.stored!=null && main.stored.closed) {
            var fresh = createOfflineInventory(inv.getSpectatedPlayerId(),inv.getSpectatedPlayerName(),options).join();
            if (!fresh.isSuccess()) return OpenResponse.closed(NotOpenedReason.generic());
            main = (MirrorInventory.Main)fresh.getInventory();
            cache.cache(main,true);
        }
        var mirror = main.options==options ? main : main.with(options);
        return show(p,mirror) ? OpenResponse.open(mirror) : OpenResponse.closed(NotOpenedReason.inventoryOpenEventCancelled());
    }
    public OpenResponse<EnderSpectatorInventoryView> openEnderSpectatorInventory(Player p,EnderSpectatorInventory inv,CreationOptions<EnderChestSlot> options) {
        if (!(inv instanceof MirrorInventory.Ender ender)) return OpenResponse.closed(NotOpenedReason.generic());
        if (!current(ender) || ender.stored!=null && ender.stored.closed) {
            var fresh = createOfflineEnderChest(inv.getSpectatedPlayerId(),inv.getSpectatedPlayerName(),options).join();
            if (!fresh.isSuccess()) return OpenResponse.closed(NotOpenedReason.generic());
            ender = (MirrorInventory.Ender)fresh.getInventory();
            cache.cache(ender,true);
        }
        var mirror = ender.options==options ? ender : ender.with(options);
        return show(p,mirror) ? OpenResponse.open(mirror) : OpenResponse.closed(NotOpenedReason.inventoryOpenEventCancelled());
    }
    private CompletableFuture<SaveResponse> save(SpectatorInventory<?> inv) {
        return CompletableFuture.completedFuture(inv instanceof MirrorInventory<?> mirror && persist(mirror) ? SaveResponse.saved(inv) : SaveResponse.notSaved(inv));
    }
    public CompletableFuture<SaveResponse> saveInventory(MainSpectatorInventory inv) { return save(inv); }
    public CompletableFuture<SaveResponse> saveEnderChest(EnderSpectatorInventory inv) { return save(inv); }
    public CompletableFuture<SpectateResponse<MainSpectatorInventory>> createOfflineInventory(UUID id,String name,CreationOptions<PlayerInventorySlot> options) {
        try {
            Player live = plugin.getServer().getPlayer(id);
            if (live!=null) return CompletableFuture.completedFuture(SpectateResponse.succeed(new MirrorInventory.Main(live,options)));
            if (!options.isUnknownPlayerSupported() && !plugin.getServer().getOfflinePlayer(id).hasPlayedBefore())
                return CompletableFuture.completedFuture(SpectateResponse.fail(NotCreatedReason.unknownTarget(
                        com.janboerman.invsee.spigot.api.target.Target.byUniqueId(id))));
            var data = new Stored(id,name,false);
            return CompletableFuture.completedFuture(SpectateResponse.succeed(new MirrorInventory.Main(data,options)));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("Cannot read Main inventory for " + id + ": " + e);
            return CompletableFuture.completedFuture(SpectateResponse.fail(NotCreatedReason.generic()));
        }
    }
    public CompletableFuture<SpectateResponse<EnderSpectatorInventory>> createOfflineEnderChest(UUID id,String name,CreationOptions<EnderChestSlot> options) {
        try {
            Player live = plugin.getServer().getPlayer(id);
            if (live!=null) return CompletableFuture.completedFuture(SpectateResponse.succeed(new MirrorInventory.Ender(live,options)));
            if (!options.isUnknownPlayerSupported() && !plugin.getServer().getOfflinePlayer(id).hasPlayedBefore())
                return CompletableFuture.completedFuture(SpectateResponse.fail(NotCreatedReason.unknownTarget(
                        com.janboerman.invsee.spigot.api.target.Target.byUniqueId(id))));
            var data = new Stored(id,name,true);
            return CompletableFuture.completedFuture(SpectateResponse.succeed(new MirrorInventory.Ender(data,options)));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("Cannot read Ender inventory for " + id + ": " + e);
            return CompletableFuture.completedFuture(SpectateResponse.fail(NotCreatedReason.generic()));
        }
    }
}
