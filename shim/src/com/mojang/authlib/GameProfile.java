package com.mojang.authlib;

import com.mojang.authlib.properties.PropertyMap;
import java.util.UUID;

/** Account of a player: id, name and signed properties. Our own class under the name plugins use. */
public record GameProfile(UUID id, String name, PropertyMap properties) {
    public GameProfile {
        if (id == null) throw new NullPointerException("Profile ID must not be null");
        if (name == null) throw new NullPointerException("Profile name must not be null");
    }
    public GameProfile(UUID id, String name) { this(id, name, new PropertyMap(com.google.common.collect.LinkedHashMultimap.create())); }
    public UUID getId() { return id; }
    public String getName() { return name; }
    public PropertyMap getProperties() { return properties; }
}
