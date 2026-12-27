package ROOT.axapi.nms.v26_4;

import ROOT.axapi.items.*;
import ROOT.axapi.items.components.DataComponent;
import ROOT.axapi.items.nbt.Tag;
import java.util.Map;
import org.mockbukkit.mockbukkit.inventory.data.ItemData;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

final class Stack implements WrappedItemStack {
    private ItemStack item;
    @SuppressWarnings("unchecked")
    Stack(Object value) {
        item = switch (value) {
            case ItemStack s -> s;
            case WrappedItemStack w -> w.toBukkit().clone();
            case byte[] data -> ItemStack.deserializeBytes(data);
            case String s when s.stripLeading().startsWith("{") -> ItemData.load((Map<String,Object>)Snbt.parse(s));
            case String s -> org.bukkit.Bukkit.getItemFactory().createItemStack(s);
            case null -> new ItemStack(Material.AIR);
            default -> throw new IllegalArgumentException("Unknown item "+value.getClass());
        };
    }
    public void update(boolean force) {}
    public ItemStack wrapped() { return item; }
    public Object asMinecraft() { return item; }
    public <T> void set(DataComponent<T> component,T value) { component.apply(this,value); }
    public void setAmount(int n) { item.setAmount(n); }
    public int getAmount() { return item.getAmount(); }
    public ItemStack toBukkit() { return item; }
    public HashedStack toHashedStack(HashGenerator generator) {
        return Buffer.Hash.of(item,generator);
    }
    public String toSNBT() { return Snbt.format(ItemData.save(item)); }
    public byte[] serialize() { return item.serializeAsBytes(); }
    public Tag serializeAsNBT() { return Tags.wrap(ItemData.save(item)); }
    public void finishEdit() {}
    public WrappedItemStack copy() { return new Stack(item.clone()); }
    public void editFrom(WrappedItemStack stack) {
        var source = stack.toBukkit();
        item.setType(source.getType());
        item.setAmount(source.getAmount());
        item.setItemMeta(source.getItemMeta());
    }
}
