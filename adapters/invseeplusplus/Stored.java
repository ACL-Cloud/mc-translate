package com.janboerman.invsee.spigot;

import java.io.IOException;
import java.util.*;
import nativehost.PlayerFile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Shared by views of the same offline inventory, even with different templates. */
final class Stored {
    final UUID id;
    final String name;
    final PlayerFile file;
    final Inventory storage;
    boolean closed;
    private final boolean ender;
    private final ItemStack[] contents;
    private ItemStack[] saved;

    Stored(UUID id,String name,boolean ender) throws IOException {
        this.id = id;
        this.name = name==null ? id.toString() : name;
        this.ender = ender;
        file = PlayerFile.load(id);
        contents = ender ? file.enderChest() : file.inventory();
        // Keep addItem and shift-click storage separate from the equipment slots.
        storage = Bukkit.createInventory(null,ender ? 27 : 36);
        storage.setContents(Arrays.copyOf(contents,storage.getSize()));
        saved = snapshot();
    }

    ItemStack equipment(int k) { return contents[k]; }
    void equipment(int k,ItemStack stack) { contents[k] = stack==null ? null : stack.clone(); }

    private ItemStack[] snapshot() {
        var items = contents.clone();
        System.arraycopy(storage.getContents(),0,items,0,storage.getSize());
        for (int i=0;i<items.length;i++) if (items[i]!=null) items[i] = items[i].clone();
        return items;
    }

    synchronized void save() throws IOException {
        var items = snapshot();
        if (Arrays.equals(items,saved)) return;
        Player player = Bukkit.getPlayer(id);
        if (player==null) {
            try {
                if (ender) file.saveEnderChest(items);
                else file.saveInventory(items);
            } catch (IOException e) {
                player = Bukkit.getPlayer(id);
                if (player==null) throw e;
            }
        }
        if (player!=null) apply(player,items);
        saved = items;
    }

    private void apply(Player player,ItemStack[] items) throws IOException {
        Inventory live = ender ? player.getEnderChest() : player.getInventory();
        // Check the whole patch first so a conflict cannot leave half a transfer.
        for (int i=0;i<items.length;i++) {
            if (Objects.equals(items[i],saved[i])) continue;
            var current = i<=40 ? live.getItem(i) : MirrorInventory.gear(player,i);
            if (current!=null && current.isEmpty()) current = null;
            if (!Objects.equals(current,saved[i]) && !Objects.equals(current,items[i]))
                throw new IOException("Player changed slot " + i + " while connecting");
        }
        for (int i=0;i<items.length;i++) {
            if (Objects.equals(items[i],saved[i])) continue;
            if (i<=40) live.setItem(i,items[i]);
            else MirrorInventory.gear(player,i,items[i]);
        }
        player.updateInventory();
    }
}
