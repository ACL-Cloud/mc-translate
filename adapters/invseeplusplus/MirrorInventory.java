package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.*;
import com.janboerman.invsee.spigot.api.logging.Difference;
import com.janboerman.invsee.spigot.api.target.Target;
import com.janboerman.invsee.spigot.api.template.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.*;

abstract class MirrorInventory<S extends Enum<S>> implements SpectatorInventory<S>,SpectatorInventoryView<S> {
    final HumanEntity target;
    final Inventory source;
    final Inventory display;
    final int[] mapping;
    final CreationOptions<S> options;
    final String title;
    final Difference changes = new Difference();

    MirrorInventory(HumanEntity target,Inventory source,CreationOptions<S> options,int count) {
        this.target = target;
        this.source = source;
        this.options = options;
        title = options.getTitle().titleFor(getTarget());
        int[] slots = new int[54];
        Arrays.fill(slots,-1);
        int size = 9;
        for (int i=0;i<54;i++) {
            S slot = options.getMirror().getSlot(i);
            if (slot == null) continue;
            int index = slot instanceof PlayerInventorySlot p ? p.defaultIndex() : ((EnderChestSlot)slot).defaultIndex();
            if (index >= 0 && index < count) {
                slots[i] = index;
                size = (i/9+1)*9;
            }
        }
        mapping = Arrays.copyOf(slots,source instanceof PlayerInventory ? 54 : size);
        display = Bukkit.createInventory(null,mapping.length,title);
        refresh();
    }
    final void refresh() {
        ItemStack[] data = source.getContents();
        for (int i=0;i<mapping.length;i++) {
            int k = mapping[i];
            if (k>=0 && k<data.length && !Objects.equals(display.getItem(i),data[k])) display.setItem(i,copy(data[k]));
        }
    }
    private static ItemStack copy(ItemStack s) { return s == null || s.isEmpty() ? null : s.clone(); }
    void commit(ItemStack[] before) {
        var after = display.getContents();
        for (int i=0;i<mapping.length;i++) {
            if (mapping[i]>=0 && !Objects.equals(before[i],after[i])) source.setItem(mapping[i],copy(after[i]));
        }
        for (int i=0;i<before.length;i++) if (!Objects.equals(before[i],after[i])) {
            if (before[i]!=null) changes.accumulate(com.janboerman.invsee.spigot.api.logging.ItemType.of(before[i]),-before[i].getAmount());
            changes.accumulate(after[i]);
        }
        if (target instanceof org.bukkit.entity.Player p) p.updateInventory();
    }
    boolean accepts(int i,ItemStack item) {
        int k = mapping[i];
        if (k<0) return false;
        if (!(source instanceof PlayerInventory) || item==null || item.isEmpty() || k<36 || k==40) return true;
        return item.getAmount()==1 && item.getType().getEquipmentSlot()==switch(k) {
            case 36 -> EquipmentSlot.FEET;
            case 37 -> EquipmentSlot.LEGS;
            case 38 -> EquipmentSlot.CHEST;
            default -> EquipmentSlot.HEAD;
        };
    }
    public Target getTarget() { return Target.byPlayer(target); }
    public String getSpectatedPlayerName() { return target.getName(); }
    public UUID getSpectatedPlayerId() { return target.getUniqueId(); }
    public String getTitle() { return title; }
    public Difference getTrackedDifference() { return changes; }
    public Mirror<S> getMirror() { return options.getMirror(); }
    public CreationOptions<S> getCreationOptions() { return options; }
    public int getSize() { return display.getSize(); }
    public int getMaxStackSize() { return source.getMaxStackSize(); }
    public void setMaxStackSize(int size) { source.setMaxStackSize(size); }
    public ItemStack getItem(int i) { return mapping[i]<0 ? null : source.getItem(mapping[i]); }
    public void setItem(int i,ItemStack item) { if (accepts(i,item)) { source.setItem(mapping[i],item); display.setItem(i,copy(item)); } }
    public ItemStack[] getContents() { refresh(); return display.getContents(); }
    public void setContents(ItemStack[] items) {
        if (items.length>getSize()) throw new IllegalArgumentException("Too many slots");
        for (int i=0;i<getSize();i++) setItem(i,i<items.length ? items[i] : null);
    }
    public HashMap<Integer,ItemStack> addItem(ItemStack... items) { var rest=source.addItem(items); refresh(); return rest; }
    public HashMap<Integer,ItemStack> removeItem(ItemStack... items) { var rest=source.removeItem(items); refresh(); return rest; }
    public HashMap<Integer,ItemStack> removeItemAnySlot(ItemStack... items) { var rest=source.removeItemAnySlot(items); refresh(); return rest; }
    public boolean contains(Material m) { return source.contains(m); }
    public boolean contains(ItemStack s) { return source.contains(s); }
    public boolean contains(Material m,int n) { return source.contains(m,n); }
    public boolean contains(ItemStack s,int n) { return source.contains(s,n); }
    public boolean containsAtLeast(ItemStack s,int n) { return source.containsAtLeast(s,n); }
    public HashMap<Integer,? extends ItemStack> all(Material m) { refresh(); return display.all(m); }
    public HashMap<Integer,? extends ItemStack> all(ItemStack s) { refresh(); return display.all(s); }
    public int first(Material m) { refresh(); return display.first(m); }
    public int first(ItemStack s) { refresh(); return display.first(s); }
    public int firstEmpty() {
        for (int i=0;i<getSize();i++) if (mapping[i]>=0 && getItem(i)==null) return i;
        return -1;
    }
    public boolean isEmpty() { return source.isEmpty(); }
    public void remove(Material m) { source.remove(m); refresh(); }
    public void remove(ItemStack s) { source.remove(s); refresh(); }
    public void clear(int i) { setItem(i,null); }
    public void clear() { setContents(new ItemStack[0]); }
    public int close() { return display.close(); }
    public List<HumanEntity> getViewers() { return display.getViewers(); }
    public InventoryType getType() { return InventoryType.CHEST; }
    public InventoryHolder getHolder() { return target; }
    public InventoryHolder getHolder(boolean snapshot) { return target; }
    public ListIterator<ItemStack> iterator() { return iterator(0); }
    public ListIterator<ItemStack> iterator(int i) { refresh(); return display.iterator(i); }
    public Location getLocation() { return target.getLocation(); }

    static final class Main extends MirrorInventory<PlayerInventorySlot> implements MainSpectatorInventory,MainSpectatorInventoryView {
        Main(HumanEntity target,CreationOptions<PlayerInventorySlot> options) { super(target,target.getInventory(),options,41); }
        public MainSpectatorInventory getTopInventory() { return this; }
        public ItemStack[] getStorageContents() { return Arrays.copyOf(source.getContents(),36); }
        public void setStorageContents(ItemStack[] a) { write(0,36,a); }
        public ItemStack[] getArmourContents() { return Arrays.copyOfRange(source.getContents(),36,40); }
        public void setArmourContents(ItemStack[] a) { write(36,4,a); }
        public ItemStack[] getOffHandContents() { return new ItemStack[]{source.getItem(40)}; }
        public void setOffHandContents(ItemStack[] a) { write(40,1,a); }
        private void write(int start,int count,ItemStack[] a) {
            for (int i=0;i<count;i++) source.setItem(start+i,i<a.length ? a[i] : null);
            refresh();
        }
        public void setCursorContents(ItemStack item) { target.setItemOnCursor(item); }
        public ItemStack getCursorContents() { return target.getItemOnCursor(); }
        public int getPersonalContentsSize() { return 0; }
        public ItemStack[] getPersonalContents() { return new ItemStack[0]; }
        public void setPersonalContents(ItemStack[] items) {
            if (items.length!=0) throw new UnsupportedOperationException("Crafting grid unavailable");
        }
    }
    static final class Ender extends MirrorInventory<EnderChestSlot> implements EnderSpectatorInventory,EnderSpectatorInventoryView {
        Ender(HumanEntity target,CreationOptions<EnderChestSlot> options) { super(target,target.getEnderChest(),options,target.getEnderChest().getSize()); }
        public EnderSpectatorInventory getTopInventory() { return this; }
    }
}
