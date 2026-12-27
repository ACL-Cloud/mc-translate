package ROOT.adventure.platform.bukkit;

import ROOT.adventure.platform.facet.Facet;
import ROOT.adventure.text.Component;
import org.bukkit.entity.Player;

class CraftBukkitFacet$ActionBar implements Facet.ActionBar<Player, Object> {
    @Override public Object createMessage(Player viewer, Component message) { return Native.text(message); }
    @Override public void sendMessage(Player viewer, Object message) { viewer.sendActionBar((net.kyori.adventure.text.Component) message); }
}
