package com.mojang.serialization;

import java.util.Optional;

public record DataResult<T>(T value) {
    public Optional<T> result() { return Optional.ofNullable(value); }
}
