package com.mojang.serialization;

import java.util.Optional;

public record DataResult<T>(T value) {
    public Optional<T> result() { return Optional.ofNullable(value); }
    public T getOrThrow(java.util.function.Function<String,? extends RuntimeException> error) {
        if (value==null) throw error.apply("Invalid value");
        return value;
    }
}
