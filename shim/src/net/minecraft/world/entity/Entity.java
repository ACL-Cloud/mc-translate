package net.minecraft.world.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;

/** Link from server names to the API object. */
public abstract class Entity {
    protected static final EntityDataAccessor<Byte> DATA_SHARED_FLAGS_ID = new EntityDataAccessor<>(0);
    private final org.bukkit.entity.Entity bukkit;
    protected Entity(org.bukkit.entity.Entity bukkit) { this.bukkit = bukkit; }
    public org.bukkit.entity.Entity getBukkitEntity() { return bukkit; }
    public int getId() { return bukkit.getEntityId(); }
    public java.util.UUID getUUID() { return bukkit.getUniqueId(); }
    public SynchedEntityData getEntityData() { return new SynchedEntityData(bukkit); }
}
