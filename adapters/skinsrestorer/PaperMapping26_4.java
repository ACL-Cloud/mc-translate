package net.skinsrestorer.bukkit.mappings;

import java.util.Set;
import nativehost.Skins;
import net.skinsrestorer.viaversion.ViaRefreshProvider;
import org.bukkit.entity.Player;

public class PaperMapping26_4 implements IMapping {
    @Override public void accept(Player player, ViaRefreshProvider via) { Skins.refresh(player); }
    @Override public void resendInfoPackets(Player shown, Player to) { if (shown == to) Skins.refresh(to); }
    @Override public Set<String> getPaperMinecraftVersionIds() { return Set.of("26.4+"); }
}
