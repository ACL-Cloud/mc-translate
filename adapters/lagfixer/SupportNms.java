package xyz.lychee.lagfixer.nms.v26_3;

import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;
import xyz.lychee.lagfixer.objects.ReflectionSupportNms;

public class SupportNms extends ReflectionSupportNms {
    @Override public ItemStack createSkull(String base64) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        UUID id = UUID.randomUUID();
        var profile = Bukkit.createProfile(id, id.toString().substring(0, 16));
        profile.setProperty(new ProfileProperty("textures", base64));
        head.editMeta(SkullMeta.class, m -> m.setPlayerProfile(profile));
        return head;
    }
    @Override public int getTileEntitiesCount(Chunk c) { return c.isLoaded() ? c.getTileEntities().length : 0; }
    @Override public int getPlayerPing(Player p) { return p.getPing(); }
    @Override public double getTps() { return Bukkit.getTPS()[0]; }
    @Override public void setViewDistance(World w, int view) { w.setViewDistance(Math.clamp(view, 2, 32)); }
    @Override public void setSimulationDistance(World w, int simulation) { w.setSimulationDistance(Math.clamp(simulation, 2, w.getViewDistance())); }
    @Override public void hideEntity(Plugin plugin, Player p, Entity e) { p.hideEntity(plugin, e); }
    @Override public void showEntity(Plugin plugin, Player p, Entity e) { p.showEntity(plugin, e); }
    @Override public void setEntityAi(Entity e, boolean on) {
        if (!(e instanceof Creature c) || c.hasAI() == on) return;
        c.setAI(on);
        c.setAggressive(on);
        c.setSilent(!on);
        c.setCollidable(on);
    }
}
