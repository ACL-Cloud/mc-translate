package de.tr7zw.nbtapi;

import nativehost.Nbt;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

public final class NBTChunk {
    private final Chunk chunk;
    public NBTChunk(Chunk chunk) { this.chunk = chunk; }

    public NBTCompound getPersistentDataContainer() {
        // Chunk wrappers are transient. The world owns the data across lookups.
        var data = chunk.getWorld().getPersistentDataContainer();
        var key = new NamespacedKey("nativehost", "chunk/" + chunk.getX() + "/" + chunk.getZ());
        return new NBTCompound(null, null) {
            @Override public Object getCompound() {
                byte[] bytes = data.get(key, PersistentDataType.BYTE_ARRAY);
                return bytes == null ? new CompoundTag() : new CompoundTag(Nbt.compound(bytes));
            }
            @Override protected void setCompound(Object value) {
                var tag = (CompoundTag) value;
                if (tag.keySet().isEmpty()) data.remove(key);
                else data.set(key, PersistentDataType.BYTE_ARRAY, Nbt.bytes(tag.raw()));
            }
        };
    }
}
