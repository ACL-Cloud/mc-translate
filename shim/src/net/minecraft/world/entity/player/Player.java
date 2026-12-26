package net.minecraft.world.entity.player;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.world.entity.LivingEntity;

public abstract class Player extends LivingEntity {
    protected Player(org.bukkit.entity.Entity bukkit) { super(bukkit); }

    public GameProfile getGameProfile() {
        org.bukkit.entity.Player p = (org.bukkit.entity.Player) getBukkitEntity();
        GameProfile g = new GameProfile(p.getUniqueId(), p.getName());
        for (var x : p.getPlayerProfile().getProperties()) g.properties().put(x.getName(), new Property(x.getName(), x.getValue(), x.getSignature()));
        return g;
    }
}
