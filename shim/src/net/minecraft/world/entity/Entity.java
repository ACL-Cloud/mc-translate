package net.minecraft.world.entity;

/** Link from server names to the API object. */
public abstract class Entity {
    private final org.bukkit.entity.Entity bukkit;
    protected Entity(org.bukkit.entity.Entity bukkit) { this.bukkit = bukkit; }
    public org.bukkit.entity.Entity getBukkitEntity() { return bukkit; }
    public int getId() { return bukkit.getEntityId(); }
    public java.util.UUID getUUID() { return bukkit.getUniqueId(); }
}
