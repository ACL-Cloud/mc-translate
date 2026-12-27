package net.minecraft.network.syncher;

/** What clients know of an entity; the server keeps the values. */
public final class SynchedEntityData {
    private final org.bukkit.entity.Entity owner;
    public SynchedEntityData(org.bukkit.entity.Entity owner) { this.owner = owner; }
    /** Writing the same value again makes the server send it. */
    public void markDirty(EntityDataAccessor<?> what) { if (what.id() == 0) owner.setGlowing(owner.isGlowing()); }
}
