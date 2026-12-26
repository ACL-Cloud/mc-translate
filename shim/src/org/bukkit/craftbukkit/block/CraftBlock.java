package org.bukkit.craftbukkit.block;

import nativehost.NBlock;
import nativehost.NWorld;

/** Name plugins look for by reflection. */
public final class CraftBlock extends NBlock {
    public CraftBlock(NWorld world, int x, int y, int z) { super(world, x, y, z); }
}
