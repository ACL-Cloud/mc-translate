package me.neznamy.tab.platforms.bukkit.paper_26_2;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import java.util.UUID;
import me.neznamy.tab.platforms.bukkit.BukkitTabPlayer;
import me.neznamy.tab.platforms.bukkit.provider.*;
import me.neznamy.tab.shared.platform.*;
import nativehost.Packets;
import nativehost.Wire;
import org.bukkit.entity.Player;

public class NMSImplementationProvider implements ImplementationProvider {
    private final ComponentConverter<?> texts = new NMSComponentConverter();
    @Override public Scoreboard newScoreboard(BukkitTabPlayer p) { return new NMSPacketScoreboard(p); }
    @Override public TabList newTabList(BukkitTabPlayer p) { return new NMSPacketTabList(p); }
    @Override public ComponentConverter<?> getComponentConverter() { return texts; }
    @Override public Channel getChannel(Player p) { return Packets.channel(p); }
    @Override public int getPing(BukkitTabPlayer p) { return p.getPlayer().getPing(); }

    @Override public TabListEntryTracker newTabListEntryTracker(Player p) {
        return new NettyTabListEntryTracker(getChannel(p)) {
            // The server may already have sent the list when the plugin starts to look at it.
            { for (Player x : org.bukkit.Bukkit.getOnlinePlayers()) if (p.canSee(x)) tablistEntries.add(x.getUniqueId()); tablistEntries.add(p.getUniqueId()); }
            @Override public void onPacketSend(Object packet) {
                ByteBuf b = Packets.payload(packet);
                if (b == null) return;
                Wire w = new Wire(b);
                int id = w.v();
                if (id == Wire.INFO_REMOVE) for (int n = w.v(); n > 0; n--) tablistEntries.remove(w.uuid());
                if (id == Wire.INFO) Wire.entries(w, (actions, who, name, start) -> { if ((actions & 1) != 0) tablistEntries.add(who); return null; });
            }
        };
    }
}
