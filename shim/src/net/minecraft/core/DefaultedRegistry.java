package net.minecraft.core;

import java.util.*;
import net.minecraft.resources.*;

public final class DefaultedRegistry<T> implements Registry<T> {
    private final Map<Identifier,T> entries=new LinkedHashMap<>();
    private final ResourceKey<Registry<T>> key;
    public DefaultedRegistry(ResourceKey<Registry<T>> key) { this.key=key; }
    public void add(Identifier name,T value) { entries.put(name,value); }
    public int getId(T value) { return new ArrayList<>(entries.values()).indexOf(value); }
    public T getValue(Identifier id) { return entries.get(id); }
    public ResourceKey<Registry<T>> key() { return key; }
    public Iterator<T> iterator() { return Collections.unmodifiableCollection(entries.values()).iterator(); }
}
