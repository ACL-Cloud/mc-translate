package net.minecraft.tags;

public record TagKey<T extends org.bukkit.Keyed>(org.bukkit.Tag<T> tag) {}
