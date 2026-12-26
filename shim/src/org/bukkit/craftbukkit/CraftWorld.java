package org.bukkit.craftbukkit;

import java.util.List;
import nativehost.NWorld;

/** Name plugins look for by reflection. */
public final class CraftWorld extends NWorld {
    public CraftWorld(List<Object> d) { super(d); }
    private net.minecraft.server.level.ServerLevel level;
    public net.minecraft.server.level.ServerLevel getHandle() { return level == null ? level = new net.minecraft.server.level.ServerLevel(this) : level; }
}
