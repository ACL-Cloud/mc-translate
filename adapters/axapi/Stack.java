package ROOT.nms.v26_4;

import ROOT.items.*;
import ROOT.items.components.DataComponent;
import ROOT.items.nbt.Tag;
import java.util.Base64;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

final class Stack implements WrappedItemStack {
    private ItemStack item;
    Stack(Object value) {
        item = switch (value) {
            case ItemStack s -> s;
            case WrappedItemStack w -> w.toBukkit().clone();
            case byte[] data -> ItemStack.deserializeBytes(data);
            case String s when s.startsWith("bukkit:") -> ItemStack.deserializeBytes(Base64.getDecoder().decode(s.substring(7)));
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
        var copy = item.clone();
        return (other,hash) -> other != null && copy.equals(other.toBukkit());
    }
    public String toSNBT() { return "bukkit:"+Base64.getEncoder().encodeToString(serialize()); }
    public byte[] serialize() { return item.serializeAsBytes(); }
    public Tag serializeAsNBT() {
        var tag = new Tags();
        tag.putString("id",item.getType().getKey().toString());
        tag.putInt("count",getAmount());
        tag.putByteArray("bukkit",serialize());
        return tag;
    }
    public void finishEdit() {}
    public WrappedItemStack copy() { return new Stack(item.clone()); }
    public void editFrom(WrappedItemStack stack) {
        var source = stack.toBukkit();
        item.setType(source.getType());
        item.setAmount(source.getAmount());
        item.setItemMeta(source.getItemMeta());
    }
}
