package net.minecraft.server.players;

import com.mojang.authlib.GameProfile;
import java.util.UUID;

public record NameAndId(UUID id, String name) {
    public NameAndId(GameProfile profile) { this(profile.id(), profile.name()); }
}
