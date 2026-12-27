package de.tr7zw.nbtapi;

import net.minecraft.nbt.CompoundTag;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.persistence.PersistentDataContainer;

public final class NBTPersistentDataContainer extends NBTCompound {
    private final PersistentDataContainer data;
    public NBTPersistentDataContainer(PersistentDataContainer data) { this(data, false); }
    protected NBTPersistentDataContainer(PersistentDataContainer data, boolean readOnly) {
        super(null, null, readOnly);
        this.data = data;
    }
    @Override public Object getCompound() { return new CraftPersistentDataContainer(data).toTagCompound(); }
    @Override protected void setCompound(Object value) {
        if (isReadOnly()) throw new NbtApiException("Read-only data");
        var target = new CraftPersistentDataContainer(data);
        target.getRaw().clear();
        target.putAll((CompoundTag) value);
    }
}
