package org.bukkit.craftbukkit.entity;

/** Name plugins look for by reflection. */
public interface CraftEntity extends org.bukkit.entity.Entity {
    net.minecraft.world.entity.Entity getHandle();
}
