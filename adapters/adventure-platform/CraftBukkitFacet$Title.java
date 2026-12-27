package ROOT.adventure.platform.bukkit;

import ROOT.adventure.platform.facet.Facet;
import ROOT.adventure.text.Component;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.title.TitlePart;
import org.bukkit.entity.Player;

class CraftBukkitFacet$Title implements Facet.Title<Player, Object, List<Object>, List<?>> {
    private record Part(TitlePart<net.kyori.adventure.text.Component> part, net.kyori.adventure.text.Component text) {}

    @Override public Object createMessage(Player viewer, Component message) { return Native.text(message); }
    @Override public List<Object> createTitleCollection() { return new ArrayList<>(); }
    @Override public void contributeTitle(List<Object> all, Object title) { all.add(new Part(TitlePart.TITLE, (net.kyori.adventure.text.Component) title)); }
    @Override public void contributeSubtitle(List<Object> all, Object title) { all.add(new Part(TitlePart.SUBTITLE, (net.kyori.adventure.text.Component) title)); }
    @Override public void contributeTimes(List<Object> all, int in, int stay, int out) { all.add(net.kyori.adventure.title.Title.Times.times(ticks(in), ticks(stay), ticks(out))); }
    @Override public List<?> completeTitle(List<Object> all) { return all; }
    @Override public void showTitle(Player viewer, List<?> title) {
        for (Object x : title) {
            if (x instanceof Part p) viewer.sendTitlePart(p.part, p.text);
            else viewer.sendTitlePart(TitlePart.TIMES, (net.kyori.adventure.title.Title.Times) x);
        }
    }
    @Override public void clearTitle(Player viewer) { viewer.clearTitle(); }
    @Override public void resetTitle(Player viewer) { viewer.resetTitle(); }
    private static Duration ticks(int n) { return Duration.ofMillis(n * 50L); }
}
