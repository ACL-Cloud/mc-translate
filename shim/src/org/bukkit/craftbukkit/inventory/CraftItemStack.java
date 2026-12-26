package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.ItemStack;

/** Conversions between items of the API and the server names. */
public final class CraftItemStack {
    private CraftItemStack() {}
    public static net.minecraft.world.item.ItemStack asNMSCopy(ItemStack s) { return s == null || s.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(s.clone()); }
    public static ItemStack asBukkitCopy(net.minecraft.world.item.ItemStack s) { return s.bukkit().clone(); }
    public static ItemStack asCraftMirror(net.minecraft.world.item.ItemStack s) { return s.bukkit(); }
    public static ItemStack asCraftCopy(ItemStack s) { return s.clone(); }
}
