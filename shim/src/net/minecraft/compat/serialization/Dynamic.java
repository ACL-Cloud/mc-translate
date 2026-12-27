package com.mojang.serialization;

public record Dynamic<T>(DynamicOps<T> ops, T getValue) {}
