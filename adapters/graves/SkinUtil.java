package com.ranull.graves.util;

import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.block.Skull;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

// The skin of a player and of a head, by the server's own interface instead of its private fields.
public final class SkinUtil {
    public static void setSkullBlockTexture(Skull skull, String name, String base64) {
        var profile = Bukkit.createProfileExact(UUID.randomUUID(), name.length() > 16 ? name.substring(0, 16) : name);
        profile.setProperty(new ProfileProperty("textures", base64));
        skull.setPlayerProfile(profile);
    }
    private static ProfileProperty textures(Entity entity) {
        if (entity instanceof Player player)
            for (ProfileProperty p : player.getPlayerProfile().getProperties()) if (p.getName().equals("textures")) return p;
        return null;
    }
    public static String getTexture(Entity entity) {
        var skin = textures(entity);
        return skin == null ? null : skin.getValue();
    }
    public static String getSignature(Entity entity) {
        var skin = textures(entity);
        return skin == null ? null : skin.getSignature();
    }
}
