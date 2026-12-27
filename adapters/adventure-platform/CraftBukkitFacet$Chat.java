package ROOT.adventure.platform.bukkit;

import ROOT.adventure.identity.Identity;
import ROOT.adventure.platform.facet.Facet;
import ROOT.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

class CraftBukkitFacet$Chat implements Facet.Chat<CommandSender, Object> {
    @Override public boolean isApplicable(CommandSender viewer) { return viewer instanceof Player; }
    @Override public Object createMessage(CommandSender viewer, Component message) { return Native.text(message); }
    @Override public void sendMessage(CommandSender viewer, Identity source, Object message, Object type) {
        viewer.sendMessage((net.kyori.adventure.text.Component) message);
    }
}
