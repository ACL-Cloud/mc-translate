package dev.geco.gsit.mcv.v26_3.model;

import dev.geco.gsit.mcv.v26_3.event.PacketHandler;
import dev.geco.gsit.model.CrawlType;
import org.bukkit.entity.Player;

public final class Crawl implements dev.geco.gsit.model.Crawl {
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
    }
    public void stop() {
        player.setSwimming(swimming);
        PacketHandler.reset(player);
    }
    public Player getPlayer() { return player; }
    public CrawlType getCrawlType() { return type; }
    public long getLifetimeInNanoSeconds() { return started == 0 ? 0 : System.nanoTime()-started; }
}
