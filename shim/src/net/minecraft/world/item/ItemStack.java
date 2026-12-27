package net.minecraft.world.item;

import com.mojang.serialization.*;
import nativehost.ItemData;
import net.minecraft.core.component.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Wraps an item of the API for plugins that go through server classes. */
public final class ItemStack implements DataComponentHolder {
    public static final Codec<ItemStack> CODEC = new Codec<>() {
        public DataResult<Object> encodeStart(DynamicOps<?> ops, ItemStack item) {
            return new DataResult<>(new CompoundTag(ItemData.save(item.bukkit())).copy());
        }
        public DataResult<ItemStack> parse(DynamicOps<?> ops, Object value) {
            CompoundTag tag = (CompoundTag) value;
            return new DataResult<>(new ItemStack(ItemData.load(tag.raw())));
        }
    };
    @SuppressWarnings("unchecked")
    public <T> T get(DataComponentType<T> type) {
        if (type != DataComponents.CUSTOM_DATA || isEmpty()) return null;
        var patch = new CompoundTag(ItemData.components(bukkit.getItemMeta(), bukkit.getType()));
        var tag = patch.getCompound(type.key());
        return tag == null ? null : (T) new CustomData(tag);
    }
    public <T> T set(DataComponentType<T> type, T value) {
        if (type != DataComponents.CUSTOM_DATA || isEmpty()) throw new IllegalArgumentException(type.key());
        T old = get(type);
        var root = new CompoundTag(ItemData.save(bukkit));
        var patch = root.getCompound("components");
        if (patch == null) root.put("components", patch = new CompoundTag());
        if (value == null) patch.remove(type.key());
        else patch.put(type.key(), ((CustomData) value).copyTag());
        bukkit.setItemMeta(ItemData.load(root.raw()).getItemMeta());
        return old;
    }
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
    public boolean is(net.minecraft.tags.TagKey<org.bukkit.Material> key) {
        return !isEmpty() && key.tag()!=null && key.tag().isTagged(bukkit.getType());
    }
}
