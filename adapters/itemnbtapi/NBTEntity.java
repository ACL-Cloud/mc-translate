package de.tr7zw.nbtapi;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;

public class NBTEntity extends NBTCompound {
    private final net.minecraft.world.entity.Entity handle;
    private final CompoundTag snapshot;
    private boolean closed;

    public NBTEntity(Entity entity) { this(entity, false); }
    protected NBTEntity(Entity entity, boolean readOnly) {
        super(null, null, readOnly);
        handle = new net.minecraft.world.entity.Entity(java.util.Objects.requireNonNull(entity)) {};
        snapshot = readOnly ? read() : null;
    }
    private void check() {
        if (closed || !Bukkit.isPrimaryThread()) throw new NbtApiException("Entity access outside synchronous scope");
    }
    private CompoundTag read() {
        check();
        var tag = new CompoundTag();
        handle.saveWithoutId(new TagValueOutput(tag));
        return tag;
    }
    @Override protected void setClosed() { closed = true; }
    @Override protected boolean isClosed() { return closed; }
    @Override public Object getCompound() { return snapshot == null ? read() : snapshot; }
    @Override protected void setCompound(Object value) {
        check();
        if (isReadOnly()) throw new NbtApiException("Read-only entity");
        handle.load(new TagValueInput((CompoundTag) value));
    }
    public NBTCompound getPersistentDataContainer() {
        return new NBTPersistentDataContainer(handle.getBukkitEntity().getPersistentDataContainer(), isReadOnly());
    }
}
