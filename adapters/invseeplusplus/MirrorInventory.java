package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.*;
import com.janboerman.invsee.spigot.api.logging.Difference;
import com.janboerman.invsee.spigot.api.target.Target;
import com.janboerman.invsee.spigot.api.template.*;
import java.util.*;
import nativehost.Convert;
import nativehost.Host;
import nativehost.NPlayer;
import org.bukkit.*;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.*;

abstract class MirrorInventory<S extends Enum<S>> implements SpectatorInventory<S>,SpectatorInventoryView<S> {
    final HumanEntity target;
    final Stored stored;
    final Inventory source;
    final Inventory display;
    final int[] mapping;
    private final boolean[] markers = new boolean[54];
    final CreationOptions<S> options;
    final String title;
    final Difference changes = new Difference();

    MirrorInventory(HumanEntity target,Stored stored,Inventory source,CreationOptions<S> options,int count) {
        this.target = target;
        this.stored = stored;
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
        mapping = Arrays.copyOf(slots,this instanceof Main ? 54 : size);
        display = Bukkit.createInventory(null,mapping.length,title);
        refresh();
    }
    private ItemStack marker(int k) {
        var palette = options.getPlaceholderPalette();
        if (palette==null) return null;
        if (k<0) return palette.inaccessible();
        if (!(this instanceof Main)) return null;
        return switch (k) {
            case 36 -> palette.armourBoots();
            case 37 -> palette.armourLeggings();
            case 38 -> palette.armourChestplate();
            case 39 -> palette.armourHelmet();
            case 40 -> palette.offHand();
            case 41 -> palette.body();
            case 42 -> palette.saddle();
            case 43 -> palette.cursor();
            default -> k<45 ? null : k-45<personalSize() ? palette.generic() : palette.inaccessible();
        };
    }

    final Inventory grid() {
        if (target==null) return null;
        var view = target.getOpenInventory();
        if (view==null || (view.getType()!=InventoryType.CRAFTING && view.getType()!=InventoryType.WORKBENCH)) return null;
        return view.getTopInventory();
    }
    final int personalSize() {
        Inventory grid = grid();
        return grid==null ? 4 : Math.min(9,grid.getSize()-1);
    }
    private static EquipmentSlot equipment(int k) { return k==41 ? EquipmentSlot.BODY : EquipmentSlot.SADDLE; }
    static ItemStack gear(HumanEntity player,int k) {
        if (player instanceof NPlayer)
            return Convert.item(Host.call("e.equipment",player.getUniqueId().toString(),equipment(k).name()));
        try { return player.getInventory().getItem(equipment(k)); }
        catch (IllegalArgumentException unavailable) { return null; }
    }
    static void gear(HumanEntity player,int k,ItemStack stack) {
        if (player instanceof NPlayer)
            Host.call("e.setequipment",player.getUniqueId().toString(),equipment(k).name(),Convert.item(stack));
        else player.getInventory().setItem(equipment(k),stack);
    }
    final ItemStack read(int k) {
        if (k<0) return null;
        if (stored!=null && k>=36) return k<=42 ? stored.equipment(k) : null;
        if (!(this instanceof Main) || k<=40) return source.getItem(k);
        if (k<=42) return gear(target,k);
        if (k==43) return target.getItemOnCursor();
        var grid = grid();
        return grid!=null && k-44<grid.getSize() ? grid.getItem(k-44) : null;
    }
    final void put(int k,ItemStack item) {
        if (stored!=null && k>=36) {
            if (k<=42) stored.equipment(k,item);
        } else if (!(this instanceof Main) || k<=40) source.setItem(k,item);
        else if (k<=42) gear(target,k,item);
        else if (k==43) target.setItemOnCursor(item);
        else grid().setItem(k-44,item);
    }

    final void refresh() {
        ItemStack[] data = source.getContents();
        for (int i=0;i<mapping.length;i++) {
            int k = mapping[i];
            ItemStack item = k>=0 && k<data.length ? data[k] : read(k);
            markers[i] = item==null || item.isEmpty();
            if (markers[i]) item = marker(k);
            if (!Objects.equals(display.getItem(i),item)) display.setItem(i,copy(item));
        }
    }
    final ItemStack[] stripMarkers() {
        for (int i=0;i<mapping.length;i++) if (markers[i] && display.getItem(i)!=null) display.setItem(i,null);
        return display.getContents().clone();
    }

    private static ItemStack copy(ItemStack s) { return s == null || s.isEmpty() ? null : s.clone(); }
    void commit(ItemStack[] before) {
        var after = display.getContents();
        for (int i=0;i<mapping.length;i++) {
            if (mapping[i]>=0 && !Objects.equals(before[i],after[i])) put(mapping[i],copy(after[i]));
        }
        for (int i=0;i<before.length;i++) if (!Objects.equals(before[i],after[i])) {
            if (before[i]!=null) changes.accumulate(com.janboerman.invsee.spigot.api.logging.ItemType.of(before[i]),-before[i].getAmount());
            changes.accumulate(after[i]);
        }
        if (target instanceof org.bukkit.entity.Player p) p.updateInventory();
    }
    boolean accepts(int i,ItemStack item) {
        int k = mapping[i];
        if (k<0 || stored!=null && k>42) return false;
        if (!(this instanceof Main) || k<36 || k==40 || k==43) return true;
        if (k>=45) return grid()!=null && k-45<personalSize();
        if (item==null || item.isEmpty()) return true;
        if (k==41 || k==42) return item.getAmount()==1 && (k==42 ? item.getType()==Material.SADDLE
                : item.getType().getEquipmentSlot()==EquipmentSlot.BODY);
        return item.getAmount()==1 && item.getType().getEquipmentSlot()==switch(k) {
            case 36 -> EquipmentSlot.FEET;
            case 37 -> EquipmentSlot.LEGS;
            case 38 -> EquipmentSlot.CHEST;
            default -> EquipmentSlot.HEAD;
        };
    }
    public Target getTarget() { return stored==null ? Target.byPlayer(target) : Target.byGameProfile(stored.id,stored.name); }
    public String getSpectatedPlayerName() { return stored==null ? target.getName() : stored.name; }
    public UUID getSpectatedPlayerId() { return stored==null ? target.getUniqueId() : stored.id; }
    public String getTitle() { return title; }
    public Difference getTrackedDifference() { return changes; }
    public Mirror<S> getMirror() { return options.getMirror(); }
    public CreationOptions<S> getCreationOptions() { return options; }
    public int getSize() { return display.getSize(); }
    public int getMaxStackSize() { return source.getMaxStackSize(); }
    public void setMaxStackSize(int size) { source.setMaxStackSize(size); }
    public ItemStack getItem(int i) { ItemStack item = read(mapping[i]); return item==null || item.isEmpty() ? null : item; }
    public void setItem(int i,ItemStack item) { if (accepts(i,item)) { put(mapping[i],item); refresh(); } }
    public ItemStack[] getContents() {
        refresh();
        ItemStack[] items = display.getContents().clone();
        for (int i=0;i<items.length;i++) if (markers[i]) items[i] = null;
        return items;
    }
    private Inventory logical() {
        Inventory contents = Bukkit.createInventory(null,getSize());
        contents.setContents(getContents());
        return contents;
    }
    public void setContents(ItemStack[] items) {
        if (items.length>getSize()) throw new IllegalArgumentException("Too many slots");
        for (int i=0;i<getSize();i++) {
            var item = i<items.length ? items[i] : null;
            if (accepts(i,item)) put(mapping[i],item);
        }
        refresh();
    }
    public HashMap<Integer,ItemStack> addItem(ItemStack... items) { var rest=source.addItem(items); refresh(); return rest; }
    public HashMap<Integer,ItemStack> removeItem(ItemStack... items) { var rest=source.removeItem(items); refresh(); return rest; }
    public HashMap<Integer,ItemStack> removeItemAnySlot(ItemStack... items) { var rest=source.removeItemAnySlot(items); refresh(); return rest; }
    public boolean contains(Material m) { return logical().contains(m); }
    public boolean contains(ItemStack s) { return logical().contains(s); }
    public boolean contains(Material m,int n) { return logical().contains(m,n); }
    public boolean contains(ItemStack s,int n) { return logical().contains(s,n); }
    public boolean containsAtLeast(ItemStack s,int n) { return logical().containsAtLeast(s,n); }
    public HashMap<Integer,? extends ItemStack> all(Material m) { return logical().all(m); }
    public HashMap<Integer,? extends ItemStack> all(ItemStack s) { return logical().all(s); }
    public int first(Material m) { return logical().first(m); }
    public int first(ItemStack s) { return logical().first(s); }
    public int firstEmpty() {
        for (int i=0;i<getSize();i++) if (accepts(i,null) && getItem(i)==null) return i;
        return -1;
    }
    public boolean isEmpty() { return logical().isEmpty(); }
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
    public ListIterator<ItemStack> iterator(int i) { return Arrays.asList(getContents()).listIterator(i); }
    public Location getLocation() { return stored==null ? target.getLocation() : stored.file.location(); }

    // InvSee++ replays its weakly cached inventory on join, even after the last viewer
    // closed it. The join listener already reconciled edits, so a replay would erase
    // unrelated changes that the server loaded from disk.
    final boolean staleTransfer(SpectatorInventory<?> other) {
        return target!=null && other instanceof MirrorInventory<?> old && old.target!=target
                && getSpectatedPlayerId().equals(old.getSpectatedPlayerId());
    }

    static final class Main extends MirrorInventory<PlayerInventorySlot> implements MainSpectatorInventory,MainSpectatorInventoryView {
        Main(HumanEntity target,CreationOptions<PlayerInventorySlot> options) { super(target,null,target.getInventory(),options,54); }
        Main(Stored stored,CreationOptions<PlayerInventorySlot> options) { super(null,stored,stored.storage,options,54); }
        Main with(CreationOptions<PlayerInventorySlot> options) {
            return stored==null ? new Main(target,options) : new Main(stored,options);
        }
        @Override public void setContents(MainSpectatorInventory other) {
            if (!staleTransfer(other)) MainSpectatorInventory.super.setContents(other);
        }
        public MainSpectatorInventory getTopInventory() { return this; }
        public ItemStack[] getStorageContents() { return Arrays.copyOf(source.getContents(),36); }
        public void setStorageContents(ItemStack[] a) { write(0,36,a); }
        public ItemStack[] getArmourContents() { return new ItemStack[]{read(36),read(37),read(38),read(39)}; }
        public void setArmourContents(ItemStack[] a) { write(36,4,a); }
        public ItemStack[] getOffHandContents() { return new ItemStack[]{read(40)}; }
        public void setOffHandContents(ItemStack[] a) { write(40,1,a); }
        private void write(int start,int count,ItemStack[] a) {
            for (int i=0;i<count;i++) put(start+i,i<a.length ? a[i] : null);
            refresh();
        }
        public void setCursorContents(ItemStack item) { put(43,item); refresh(); }
        public ItemStack getCursorContents() { return read(43); }
        public int getPersonalContentsSize() { return personalSize(); }
        public ItemStack[] getPersonalContents() {
            ItemStack[] result = new ItemStack[personalSize()];
            for (int i=0;i<result.length;i++) result[i] = read(45+i);
            return result;
        }
        public void setPersonalContents(ItemStack[] items) {
            if (items.length>personalSize()) throw new IllegalArgumentException("Too many crafting ingredients");
            if (grid()==null) return;
            for (int i=0;i<personalSize();i++) put(45+i,i<items.length ? items[i] : null);
            refresh();
        }
    }
    static final class Ender extends MirrorInventory<EnderChestSlot> implements EnderSpectatorInventory,EnderSpectatorInventoryView {
        Ender(HumanEntity target,CreationOptions<EnderChestSlot> options) { super(target,null,target.getEnderChest(),options,target.getEnderChest().getSize()); }
        Ender(Stored stored,CreationOptions<EnderChestSlot> options) { super(null,stored,stored.storage,options,27); }
        Ender with(CreationOptions<EnderChestSlot> options) {
            return stored==null ? new Ender(target,options) : new Ender(stored,options);
        }
        @Override public void setContents(EnderSpectatorInventory other) {
            if (!staleTransfer(other)) EnderSpectatorInventory.super.setContents(other);
        }
        public EnderSpectatorInventory getTopInventory() { return this; }
    }
}
