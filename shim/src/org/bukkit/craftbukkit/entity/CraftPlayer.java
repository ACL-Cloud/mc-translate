package org.bukkit.craftbukkit.entity;

import java.util.UUID;
import nativehost.NPlayer;
import nativehost.NServer;

/** Name plugins look for by reflection. */
public final class CraftPlayer extends NPlayer implements CraftEntity {
    public CraftPlayer(NServer server, UUID uuid, String name, int entityId, String ip) { super(server, uuid, name, entityId, ip); }
    @Override public net.minecraft.server.level.ServerPlayer getHandle() { return nativehost.NPlayer.handle(this); }
    public com.mojang.authlib.GameProfile getProfile() { return getHandle().getGameProfile(); }
}
