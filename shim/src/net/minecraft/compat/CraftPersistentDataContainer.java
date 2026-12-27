package org.bukkit.craftbukkit.persistence;

import java.io.*;
import java.util.*;
import nativehost.Nbt;
import net.minecraft.nbt.CompoundTag;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.*;
import org.mockbukkit.mockbukkit.persistence.PersistentDataContainerMock;

public final class CraftPersistentDataContainer {
    // Bukkit keys cannot represent arbitrary SNBT keys, including uppercase names.
    private static final NamespacedKey EXTRA = new NamespacedKey("nativehost", "nbtapi");
    private final PersistentDataContainer container;
    private final Map<String,Object> values;

    public CraftPersistentDataContainer(PersistentDataContainer container) {
        this.container = container;
        try { values = Nbt.decode(container.serializeToBytes(), true); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        if (values.get(EXTRA.toString()) instanceof byte[] bytes) {
            values.remove(EXTRA.toString());
            values.putAll(Nbt.compound(bytes));
        }
    }
    public Map<String,Object> getRaw() { return values; }
    public CompoundTag toTagCompound() { return new CompoundTag(values).copy(); }
    public void putAll(CompoundTag tag) {
        values.putAll(tag.raw());
        var normal = new LinkedHashMap<String,Object>();
        var extra = new LinkedHashMap<String,Object>();
        values.forEach((key, value) -> {
            var name = NamespacedKey.fromString(key);
            if (name != null && name.toString().equals(key) && !name.equals(EXTRA)) normal.put(key, value);
            else extra.put(key, value);
        });
        var next = PersistentDataContainerMock.deserialize(normal);
        for (var key : Set.copyOf(container.getKeys())) {
            if (!key.equals(EXTRA) && !next.has(key)) container.remove(key);
        }
        next.copyTo(container, true);
        // set/remove also flushes the entity's container to the host.
        if (extra.isEmpty()) container.remove(EXTRA);
        else container.set(EXTRA, PersistentDataType.BYTE_ARRAY, Nbt.bytes(extra));
    }
}
