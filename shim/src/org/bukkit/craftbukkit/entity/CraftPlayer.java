package org.bukkit.craftbukkit.entity;

import java.util.UUID;
import nativehost.NPlayer;
import nativehost.NServer;

/** Name plugins look for by reflection. */
public final class CraftPlayer extends NPlayer {
    public CraftPlayer(NServer server, UUID uuid, String name, int entityId, String ip) { super(server, uuid, name, entityId, ip); }
}
