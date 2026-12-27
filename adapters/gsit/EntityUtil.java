package dev.geco.gsit.mcv.v26_3.util;

import dev.geco.gsit.GSitMain;
import dev.geco.gsit.mcv.v26_3.entity.SeatEntity;
import dev.geco.gsit.mcv.v26_3.model.Crawl;
import dev.geco.gsit.mcv.v26_3.model.Pose;
import dev.geco.gsit.model.CrawlType;
import dev.geco.gsit.model.PoseType;
import dev.geco.gsit.model.Seat;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.entity.*;

public final class EntityUtil implements dev.geco.gsit.util.EntityUtil {
    public EntityUtil(GSitMain plugin) {}
    public void setEntityLocation(Entity entity,Location at,boolean sync) {
        if (sync) entity.teleport(at);
        else entity.teleportAsync(at);
    }
    public boolean isSitLocationValid(Location at) {
        return at.isWorldLoaded() && at.getY() >= at.getWorld().getMinHeight() && at.getY() < at.getWorld().getMaxHeight();
    }
    public boolean isPlayerSitLocationValid(Location at) {
        return isSitLocationValid(at) && at.clone().add(0,1,0).getBlock().isPassable();
    }
    public Entity createSeatEntity(Location at,Entity rider,boolean rotate) { return SeatEntity.mount(at,rider); }
    public List<UUID> createPlayerSitEntities(Player player,Player target) {
        var stand = SeatEntity.mount(target.getLocation(),player);
        if (stand == null) return null;
        if (target.addPassenger(stand)) return List.of(stand.getUniqueId());
        stand.remove();
        return null;
    }
    public Pose createPose(Seat seat,PoseType type) { return new Pose(seat,type); }
    public Crawl createCrawl(Player p,CrawlType type) { return new Crawl(p,type); }
    public Crawl createCrawl(Player p,CrawlType type,int layers) { return new Crawl(p,type,layers); }
}
