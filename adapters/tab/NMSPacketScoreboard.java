package me.neznamy.tab.platforms.bukkit.paper_26_2;

import static me.neznamy.tab.platforms.bukkit.paper_26_2.NMSComponentConverter.text;

import io.netty.buffer.ByteBuf;
import java.util.List;
import me.neznamy.tab.platforms.bukkit.BukkitTabPlayer;
import me.neznamy.tab.shared.TAB;
import me.neznamy.tab.shared.chat.component.TabComponent;
import me.neznamy.tab.shared.platform.decorators.SafeScoreboard;
import nativehost.Packets;
import nativehost.Wire;
import net.kyori.adventure.text.Component;

public class NMSPacketScoreboard extends SafeScoreboard<BukkitTabPlayer> {
    public NMSPacketScoreboard(BukkitTabPlayer p) { super(p); }

    private void send(Wire w) { Packets.send(player.getPlayer(), w.done()); }
    /** The number as a fixed text, or as it is. */
    private static Wire number(Wire w, TabComponent c) { w.flag(c != null); return c == null ? w : w.v(2).text(text(c)); }
    private void objective(Objective o, int mode) {
        send(number(new Wire(Wire.OBJECTIVE).str(o.getName()).u(mode).text(text(o.getTitle())).v(o.getHealthDisplay().ordinal()), o.getNumberFormat()));
    }

    @Override public void registerObjective(Objective o) { objective(o, 0); }
    @Override public void updateObjective(Objective o) { objective(o, 2); }
    @Override public void unregisterObjective(Objective o) { send(new Wire(Wire.OBJECTIVE).str(o.getName()).u(1)); }
    @Override public void setDisplaySlot(Objective o) { send(new Wire(Wire.DISPLAY).v(o.getDisplaySlot().ordinal()).str(o.getName())); }
    @Override public void setScore(Score s) {
        send(number(new Wire(Wire.SCORE).str(s.getHolder()).str(s.getObjective().getName()).v(s.getValue()).maybe(text(s.getDisplayName())), s.getNumberFormat()));
    }
    @Override public void removeScore(Score s) { send(new Wire(Wire.RESET_SCORE).str(s.getHolder()).flag(true).str(s.getObjective().getName())); }

    @Override public Object createTeam(String name) { return name; }
    private static Wire team(Team t, int mode) {
        return new Wire(Wire.TEAM).str(t.getName()).u(mode).text(Component.text(t.getName())).text(text(t.getPrefix())).text(text(t.getSuffix()))
            .v(t.getVisibility().ordinal()).v(t.getCollision().ordinal()).flag(true).v(Math.min(t.getColor().ordinal(), 15)).u(t.getOptions() & 3);
    }
    @Override public void registerTeam(Team t) { send(team(t, 0).names(t.getPlayers())); }
    @Override public void updateTeam(Team t) { send(team(t, 2)); }
    @Override public void unregisterTeam(Team t) { send(new Wire(Wire.TEAM).str(t.getName()).u(1)); }

    @Override public Object onPacketSend(Object packet) {
        ByteBuf b = Packets.payload(packet);
        if (b == null) return packet;
        int first = b.readerIndex();
        Wire w = new Wire(b);
        switch (w.v()) {
            case Wire.DISPLAY -> { int slot = w.v(); TAB.getInstance().getFeatureManager().onDisplayObjective(player, slot, w.str()); }
            case Wire.OBJECTIVE -> { String name = w.str(); TAB.getInstance().getFeatureManager().onObjective(player, b.readByte(), name); }
            case Wire.TEAM -> {
                String name = w.str();
                int mode = b.readByte();
                if (mode == 1 || mode == 2) break;
                if (mode == 0) {
                    w.skipText(); w.skipText(); w.skipText(); w.v(); w.v();
                    if (b.readBoolean()) w.v();
                    b.readByte();
                }
                int end = b.readerIndex();
                List<String> had = w.names(), kept = onTeamPacket(mode, name, had);
                if (kept.equals(had)) break;
                b.readerIndex(end);
                Wire out = new Wire(io.netty.buffer.Unpooled.buffer());
                out.copy(b, first);
                return Packets.message(out.names(kept).done());
            }
            default -> {}
        }
        return packet;
    }
}
