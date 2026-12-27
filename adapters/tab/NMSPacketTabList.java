package me.neznamy.tab.platforms.bukkit.paper_26_2;

import static me.neznamy.tab.platforms.bukkit.paper_26_2.NMSComponentConverter.text;

import io.netty.buffer.*;
import java.util.*;
import me.neznamy.tab.platforms.bukkit.BukkitTabPlayer;
import me.neznamy.tab.shared.TAB;
import me.neznamy.tab.shared.chat.component.TabComponent;
import me.neznamy.tab.shared.features.layout.LayoutManagerImpl;
import me.neznamy.tab.shared.platform.decorators.TrackedTabList;
import nativehost.Packets;
import nativehost.Wire;

public class NMSPacketTabList extends TrackedTabList<BukkitTabPlayer> {
    private static final int ADD = 1, MODE = 4, LISTED = 8, PING = 16, NAME = 32, ORDER = 64, HAT = 128;
    public NMSPacketTabList(BukkitTabPlayer p) { super(p); }

    private void send(Wire w) { Packets.send(player.getPlayer(), w.done()); }
    private static Wire one(int actions, UUID id) { return new Wire(Wire.INFO).u(actions).v(1).uuid(id); }

    @Override public void removeEntry(UUID id) { send(new Wire(Wire.INFO_REMOVE).v(1).uuid(id)); }
    @Override public void updateDisplayName0(UUID id, TabComponent name) { send(one(NAME, id).maybe(text(name))); }
    @Override public void updateLatency(UUID id, int ping) { send(one(PING, id).v(ping)); }
    @Override public void updateGameMode(UUID id, int mode) { send(one(MODE, id).v(mode)); }
    @Override public void updateListed(UUID id, boolean listed) { send(one(LISTED, id).flag(listed)); }
    @Override public void updateListOrder(UUID id, int order) { send(one(ORDER, id).v(order)); }
    @Override public void updateHat(UUID id, boolean hat) { send(one(HAT, id).flag(hat)); }
    @Override public void addEntry0(Entry e) {
        Wire w = one(255, e.getUniqueId()).str(e.getName());
        Skin s = e.getSkin();
        w.v(s == null ? 0 : 1);
        if (s != null) { w.str("textures").str(s.getValue()).flag(s.getSignature() != null); if (s.getSignature() != null) w.str(s.getSignature()); }
        send(w.flag(false).v(e.getGameMode()).flag(e.isListed()).v(e.getLatency()).maybe(text(e.getDisplayName())).v(e.getListOrder()).flag(e.isShowHat()));
    }
    @Override public void setPlayerListHeaderFooter0(TabComponent header, TabComponent footer) { send(new Wire(Wire.HEADER).text(text(header)).text(text(footer))); }

    @Override public Skin getSkin() {
        for (var p : player.getPlayer().getPlayerProfile().getProperties()) if (p.getName().equals("textures")) return new Skin(p.getValue(), p.getSignature());
        return null;
    }

    private Wire change(int actions, UUID who, String name, Wire.Fields f) {
        boolean changed = false;
        TabComponent forced = (actions & NAME) == 0 ? null : getForcedDisplayNames().get(who);
        if (forced != null) {
            byte[] mine = new Wire(Unpooled.buffer()).maybe(text(forced)).done();
            if (Arrays.equals(mine, ByteBufUtil.getBytes(f.from, f.nameAt, f.nameEnd - f.nameAt))) forced = null;
            else changed = true;
        }
        if ((actions & MODE) != 0 && f.mode == 3 && getBlockedSpectators().contains(who)) { f.mode = 0; changed = true; }
        if ((actions & PING) != 0 && getForcedLatency() != null && getForcedLatency() != f.ping) { f.ping = getForcedLatency(); changed = true; }
        if ((actions & LISTED) != 0 && allPlayersHidden && f.listed && !LayoutManagerImpl.UUIDS_SET.contains(who)) { f.listed = false; changed = true; }
        if ((actions & ADD) != 0) TAB.getInstance().getFeatureManager().onEntryAdd(player, who, name);
        if (!changed) return null;
        Wire w = new Wire(Unpooled.buffer());
        if ((actions & MODE) != 0) w.v(f.mode);
        if ((actions & LISTED) != 0) w.flag(f.listed);
        if ((actions & PING) != 0) w.v(f.ping);
        if (forced != null) w.maybe(text(forced)); else w.b.writeBytes(f.from, f.nameAt, f.nameEnd - f.nameAt);
        if ((actions & ORDER) != 0) w.v(f.order);
        if ((actions & HAT) != 0) w.flag(f.hat);
        return w;
    }

    @Override public Object onPacketSend(Object packet) {
        ByteBuf b = Packets.payload(packet);
        if (b == null) return packet;
        Wire w = new Wire(b);
        int id = w.v();
        if (id == Wire.HEADER && header != null && footer != null) {
            byte[] mine = new Wire(Wire.HEADER).text(text(header)).text(text(footer)).done();
            return Arrays.equals(mine, ByteBufUtil.getBytes(Packets.payload(packet))) ? packet : Packets.message(mine);
        }
        if (id == Wire.INFO) {
            byte[] mine = Wire.entries(w, this::change);
            if (mine != null) return Packets.message(mine);
        }
        return packet;
    }
}
