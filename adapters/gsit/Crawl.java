package dev.geco.gsit.mcv.v26_3.model;

import dev.geco.gsit.mcv.v26_3.event.PacketHandler;
import dev.geco.gsit.model.CrawlType;
import dev.geco.gsit.GSitMain;
import dev.geco.gsit.model.StopReason;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityToggleSwimEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;

public final class Crawl implements dev.geco.gsit.model.Crawl, Listener {
    private final Player player;
    private final CrawlType type;
    private long started;
    private boolean swimming;
    public Crawl(Player p,CrawlType type) { this(p,type,0); }
    public Crawl(Player p,CrawlType type,int layers) { player = p; this.type = type; }
    public void start() {
        started = System.nanoTime();
        swimming = player.isSwimming();
        player.setSwimming(true);
        PacketHandler.show(player,3,null);
        var plugin = GSitMain.getInstance();
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }
    @EventHandler(ignoreCancelled=true)
    public void sneak(PlayerToggleSneakEvent event) {
        if (event.getPlayer() != player || !event.isSneaking()) return;
        var plugin = GSitMain.getInstance();
        if (plugin.getConfigService().C_GET_UP_SNEAK)
            plugin.getCrawlService().stopCrawl(this,StopReason.GET_UP);
    }
    @EventHandler(ignoreCancelled=true)
    public void swim(EntityToggleSwimEvent event) {
        if (event.getEntity() == player && !event.isSwimming()) event.setCancelled(true);
    }
    public void stop() {
        HandlerList.unregisterAll(this);
        player.setSwimming(swimming);
        PacketHandler.reset(player);
    }
    public Player getPlayer() { return player; }
    public CrawlType getCrawlType() { return type; }
    public long getLifetimeInNanoSeconds() { return started == 0 ? 0 : System.nanoTime()-started; }
}
