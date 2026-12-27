package net.minecraft.world.item.component;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.util.Optional;
import java.util.UUID;
import org.mockbukkit.mockbukkit.profile.PlayerProfileMock;

/** The player a head shows. Our own class under the name plugins use. */
public class ResolvableProfile {
    private static final UUID NONE = new UUID(0, 0);
    private final GameProfile partialProfile;

    public ResolvableProfile(GameProfile profile) { partialProfile = profile; }
    public static ResolvableProfile createResolved(GameProfile profile) { return new ResolvableProfile(profile); }
    public static ResolvableProfile createUnresolved(String name) { return new ResolvableProfile(new GameProfile(NONE, name)); }
    public static ResolvableProfile createUnresolved(UUID id) { return new ResolvableProfile(new GameProfile(id, "")); }

    public GameProfile partialProfile() { return partialProfile; }
    public GameProfile gameProfile() { return partialProfile; }
    public Optional<String> name() { return Optional.of(partialProfile.name()).filter(n -> !n.isEmpty()); }
    public Optional<UUID> id() { return Optional.of(partialProfile.id()).filter(i -> !i.equals(NONE)); }
    public PropertyMap properties() { return partialProfile.properties(); }

    public static ResolvableProfile of(PlayerProfile p) {
        if (p == null) return null;
        PropertyMap map = new PropertyMap(com.google.common.collect.LinkedHashMultimap.create());
        for (ProfileProperty x : p.getProperties()) map.put(x.getName(), new Property(x.getName(), x.getValue(), x.getSignature()));
        return new ResolvableProfile(new GameProfile(p.getId() == null ? NONE : p.getId(), p.getName() == null ? "" : p.getName(), map));
    }
    public PlayerProfile toPlayerProfile() {
        PlayerProfileMock p = new PlayerProfileMock(name().orElse(null), id().orElse(name().isPresent() ? null : NONE));
        for (Property x : properties().values()) p.setProperty(new ProfileProperty(x.name(), x.value(), x.signature()));
        return p;
    }
    @Override public boolean equals(Object o) { return o instanceof ResolvableProfile r && r.partialProfile.equals(partialProfile); }
    @Override public int hashCode() { return partialProfile.hashCode(); }
}
