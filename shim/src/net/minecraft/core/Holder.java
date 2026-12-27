package net.minecraft.core;

public interface Holder<T> {
    T value();
    static <T> Holder<T> of(T value) { return () -> value; }
}
