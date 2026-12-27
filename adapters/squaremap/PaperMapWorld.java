package xyz.jpenilla.squaremap.paper.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import squaremap.libraries.com.google.inject.assistedinject.*;
import xyz.jpenilla.squaremap.common.SquaremapDirectories;
import xyz.jpenilla.squaremap.common.config.ConfigManager;
import xyz.jpenilla.squaremap.common.render.RenderFactory;
import xyz.jpenilla.squaremap.common.web.*;
import xyz.jpenilla.squaremap.common.world.MapWorldInternal;

public final class PaperMapWorld extends MapWorldInternal {
    private final BukkitTask markers;
    @AssistedInject public PaperMapWorld(@Assisted ServerLevel level,RenderFactory renders,SquaremapDirectories paths,
            ConfigManager config,WebJsonStore json,JavaPlugin plugin,MarkerDataPublisher.Factory publisher) {
        super(level,renders,paths,config,json);
        long interval=Math.max(1,config().MARKER_API_UPDATE_INTERVAL_SECONDS)*20L;
        markers=plugin.getServer().getScheduler().runTaskTimer(plugin,publisher.create(this),interval,interval);
    }
    public BlockPos getSpawnPos() {
        var p=serverLevel().getWorld().getSpawnLocation();
        return new BlockPos(p.getBlockX(),p.getBlockY(),p.getBlockZ());
    }
    public void shutdown() {
        markers.cancel();
        super.shutdown();
    }
}
