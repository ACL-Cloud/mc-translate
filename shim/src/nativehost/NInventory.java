package nativehost;

import static nativehost.Convert.*;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.inventory.PlayerInventoryMock;

/**
 * The inventory of a connected player. Stacks handed to plugins are watched: Bukkit plugins edit them
 * in place (setAmount), so changes are sent back when the plugin code returns.
 */
final class NInventory extends PlayerInventoryMock {
    private record Given(int slot, ItemStack live, ItemStack was) {}

    private static final List<NInventory> DIRTY = new ArrayList<>();
    private final NPlayer player;
    private final List<Given> given = new ArrayList<>();

    NInventory(NPlayer p) {
        super(p);
        player = p;
    }

    private String id() { return player.getUniqueId().toString(); }

    private ItemStack give(int slot, ItemStack s) {
        if (s == null) return null;
        synchronized (DIRTY) {
            if (given.isEmpty()) DIRTY.add(this);
            given.add(new Given(slot, s, s.clone()));
        }
        return s;
    }

    static void flushAll() {
        List<NInventory> todo;
        synchronized (DIRTY) {
            if (DIRTY.isEmpty()) return;
            todo = List.copyOf(DIRTY);
            DIRTY.clear();
        }
        for (NInventory i : todo) {
            List<Given> g;
            synchronized (DIRTY) {
                g = List.copyOf(i.given);
                i.given.clear();
            }
            for (Given x : g) if (!x.live.equals(x.was) || x.live.getAmount() != x.was.getAmount()) i.setItem(x.slot, x.live);
        }
    }

    // After the hands come the places for what a mount wears, which stay empty: plugins count on them.
    private static final int SIZE = 43;
    @Override public int getSize() { return player == null ? super.getSize() : SIZE; }
    @Override public ItemStack getItem(int slot) { return player == null || slot < 0 || slot >= 41 ? null : give(slot, item(Host.call("i.get", id(), slot))); }
    @Override public void setItem(int slot, ItemStack s) {
        if (player == null) { super.setItem(slot, s); return; }
        if (slot >= 41 && slot < SIZE) return;
        synchronized (DIRTY) { given.removeIf(g -> g.slot == slot && g.live != s); }
        Host.call("i.set", id(), slot, item(s));
    }
    @Override public ItemStack[] getContents() {
        if (player == null) return super.getContents();
        ItemStack[] out = new ItemStack[SIZE];
        List<Object> all = list(Host.call("i.all", id()));
        for (int n = 0; n < out.length && n < all.size(); n++) out[n] = give(n, item(all.get(n)));
        return out;
    }
    @Override public void setContents(ItemStack[] items) {
        if (player == null) { super.setContents(items); return; }
        for (int n = 0; n < 41; n++) setItem(n, n < items.length ? items[n] : null);
    }
    @Override public void clear() { for (int n = 0; n < 41; n++) setItem(n, null); }
    @Override public void clear(int slot) { setItem(slot, null); }
    @Override public int getHeldItemSlot() { return i(Host.call("i.held", id())); }
    @Override public void setHeldItemSlot(int s) {
        if (s < 0 || s > 8) throw new IllegalArgumentException("Slot is not between 0 and 8 inclusive");
        Host.call("i.sethold", id(), s);
    }
    @Override public ItemStack getItemInMainHand() { ItemStack s = getItem(getHeldItemSlot()); return s == null ? ItemStack.empty() : s; }
    @Override public void setItemInMainHand(ItemStack s) { setItem(getHeldItemSlot(), s); }
    @Override public void setItemInMainHand(ItemStack s, boolean silent) { setItem(getHeldItemSlot(), s); }
    @Override public void setItemInOffHand(ItemStack s) { setItem(OFF_HAND, s); }
    @Override public int firstEmpty() {
        ItemStack[] all = getStorageContents();
        for (int n = 0; n < all.length; n++) if (all[n] == null) return n;
        return -1;
    }
    @Override public boolean isEmpty() { for (ItemStack s : getContents()) if (s != null) return false; return true; }
    @Override public java.util.stream.Stream<ItemStack> stream() { return java.util.Arrays.stream(getContents()).filter(java.util.Objects::nonNull); }
    @Override public java.util.ListIterator<ItemStack> iterator() { return java.util.Arrays.asList(getContents()).listIterator(); }
    @Override public boolean equals(Object o) { return o == this; }
    @Override public int hashCode() { return System.identityHashCode(this); }
}
