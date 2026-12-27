package de.oliver.fancysitula.versions.v26_4.utils;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import de.oliver.fancysitula.api.utils.FS_GameProfile;

public final class GameProfileImpl {
    public static GameProfile asVanilla(FS_GameProfile source) {
        var profile = new GameProfile(source.getUUID(),source.getName());
        source.getProperties().forEach((k,v) -> profile.properties().put(k,new Property(v.name(),v.value(),v.signature())));
        return profile;
    }
    public static FS_GameProfile fromVanilla(GameProfile source) {
        var profile = new FS_GameProfile(source.id(),source.name());
        source.properties().forEach((k,v) -> profile.getProperties().put(k,new FS_GameProfile.Property(v.name(),v.value(),v.signature())));
        return profile;
    }
}
