package eu.decentsoftware.holograms.platform.bukkit;

import eu.decentsoftware.holograms.api.utils.reflect.Version;
import eu.decentsoftware.holograms.nms.NmsAdapterFactory;
import eu.decentsoftware.holograms.nms.v26_2.NmsAdapterImpl;
import eu.decentsoftware.holograms.platform.bukkit.player.BukkitPlayer;
import eu.decentsoftware.holograms.platform.bukkit.scheduler.BukkitPlatformScheduler;
import eu.decentsoftware.holograms.platform.bukkit.server.BukkitServerPlatformService;
import org.bukkit.plugin.java.JavaPlugin;

public final class BukkitPlatformFactory {
    private final BukkitServerPlatformService servers;
    public BukkitPlatformFactory() { this(new BukkitServerPlatformService(),new NmsAdapterFactory()); }
    public BukkitPlatformFactory(BukkitServerPlatformService servers, NmsAdapterFactory factory) { this.servers = servers; }

    public BukkitPlatformBootstrap create(JavaPlugin plugin) {
        var platform = servers.detect().orElseThrow();
        // Version.resolve has no 26.4 entry. Keep the actual platform and select the newest API contract.
        Version.setCurrent(Version.v26_2);
        var adapter = new NmsAdapterImpl();
        var bridge = new BukkitPlatformAdapter(plugin,adapter.getDisplayRendererFactory(),BukkitPlayer::new,new BukkitPlatformScheduler(plugin));
        return new BukkitPlatformBootstrap(platform,adapter,bridge);
    }
}
