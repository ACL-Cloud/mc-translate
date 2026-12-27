package net.minecraft.core.component;

public interface DataComponentHolder {
    <T> T get(DataComponentType<T> type);
}
