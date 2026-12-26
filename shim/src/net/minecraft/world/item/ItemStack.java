package net.minecraft.world.item;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Wraps an item of the API for plugins that go through server classes. */
public final class ItemStack {
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> OPTIONAL_STREAM_CODEC = new StreamCodec<>() {
        @Override public ItemStack decode(RegistryFriendlyByteBuf in) { return new ItemStack(nativehost.Items.read(in.unwrap())); }
        @Override public void encode(RegistryFriendlyByteBuf out, ItemStack v) { nativehost.Items.write(out.unwrap(), v.bukkit); }
    };
    public static final ItemStack EMPTY = new ItemStack((org.bukkit.inventory.ItemStack) null);
    private final org.bukkit.inventory.ItemStack bukkit;
    public ItemStack(org.bukkit.inventory.ItemStack bukkit) { this.bukkit = bukkit; }
    public ItemStack(net.minecraft.world.level.ItemLike type, int count) { this(new org.bukkit.inventory.ItemStack(type.asItem().material(), count)); }
    public org.bukkit.inventory.ItemStack bukkit() { return bukkit == null ? org.bukkit.inventory.ItemStack.empty() : bukkit; }
    public boolean isEmpty() { return bukkit == null || bukkit.isEmpty(); }
    public int getCount() { return isEmpty() ? 0 : bukkit.getAmount(); }
}
