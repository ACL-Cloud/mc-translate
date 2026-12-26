package net.minecraft.world.item;

import org.bukkit.Material;

public class Item implements net.minecraft.world.level.ItemLike {
    private final Material type;
    public Item(Material type) { this.type = type; }
    public Material material() { return type; }
    @Override public Item asItem() { return this; }
}
