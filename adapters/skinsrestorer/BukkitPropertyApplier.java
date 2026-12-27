package net.skinsrestorer.bukkit.utils;

import java.util.Optional;
import net.skinsrestorer.shadow.javax.inject.Inject;
import nativehost.Skins;
import net.skinsrestorer.api.property.SkinProperty;
import org.bukkit.entity.Player;

public class BukkitPropertyApplier implements SkinApplyBukkitAdapter {
    @Inject public BukkitPropertyApplier() {}
    @Override public void applyProperty(Player player, SkinProperty skin) { Skins.set(player, skin.getValue(), skin.getSignature()); }
    @Override public Optional<SkinProperty> getSkinProperty(Player player) {
        return player.getPlayerProfile().getProperties().stream().filter(p -> p.getName().equals("textures"))
            .flatMap(p -> SkinProperty.tryParse(p.getName(), p.getValue(), p.getSignature()).stream()).findFirst();
    }
}
