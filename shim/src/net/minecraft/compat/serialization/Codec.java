package com.mojang.serialization;

public interface Codec<T> {
    DataResult<Object> encodeStart(DynamicOps<?> ops, T value);
    DataResult<T> parse(DynamicOps<?> ops, Object value);
}
