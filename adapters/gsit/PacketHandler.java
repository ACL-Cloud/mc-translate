package dev.geco.gsit.mcv.v26_3.event;

import dev.geco.gsit.GSitMain;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.Packets;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public final class PacketHandler implements dev.geco.gsit.event.PacketHandler {
    private record State(Player player,int pose,Location bed) {
        void send(Player viewer) {
            if (viewer.getWorld() != player.getWorld() || !viewer.canSee(player)
                || viewer.getLocation().distanceSquared(player.getLocation()) > 128*128) return;
            var meta = new Packets.Meta(player.getEntityId()).pose(6,pose);
            if (pose == 2 || bed != null) meta.bed(14,pose == 2 ? bed : null);
            Packets.send(viewer,meta.build());
        }
        void broadcast() { player.getWorld().getPlayers().forEach(this::send); }
    }
    private static final Map<UUID,State> active = new ConcurrentHashMap<>();
    private final GSitMain plugin;
    private BukkitTask refresh;
    public PacketHandler(GSitMain plugin) { this.plugin = plugin; }
    public static void show(Player p,int pose,Location bed) {
        var state = new State(p,pose,bed);
        active.put(p.getUniqueId(),state);
        state.broadcast();
    }
    public static void reset(Player p) {
        State old = active.remove(p.getUniqueId());
        if (old != null && p.isOnline()) new State(p,p.isSwimming() ? 3 : p.isSneaking() ? 5 : 0,old.bed).broadcast();
    }
    public void setupPlayerPacketHandlers() {
        if (refresh == null) refresh = Bukkit.getScheduler().runTaskTimer(plugin,() -> {
            for (var state : active.values()) {
                if (state.player.isOnline()) state.broadcast();
                else active.remove(state.player.getUniqueId(),state);
            }
        },10L,10L);
    }
    public void setupPlayerPacketHandler(Player p) { active.values().forEach(s -> s.send(p)); }
    public void removePlayerPacketHandlers() {
        if (refresh != null) refresh.cancel();
        refresh = null;
        active.values().forEach(s -> reset(s.player));
    }
    public void removePlayerPacketHandler(Player p) { reset(p); }
}
