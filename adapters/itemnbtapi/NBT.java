package de.tr7zw.nbtapi;

import com.mojang.authlib.GameProfile;
import de.tr7zw.nbtapi.iface.*;
import de.tr7zw.nbtapi.utils.nmsmappings.*;
import de.tr7zw.nbtapi.wrapper.*;
import java.io.*;
import java.util.function.*;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;

/** Keeps all callback lifetimes and chunk lookups consistent, including block-scoped data. */
public final class NBT {
    private NBT() {}
    public static boolean preloadApi() {
        for (var c : ClassWrapper.values()) if (c.isEnabled() && c.getClazz() == null) return false;
        for (var m : ReflectionMethod.values()) if (m.isCompatible() && !m.isLoaded()) return false;
        return true;
    }
    private static <A> Function<A,Void> run(Consumer<A> action) {
        return a -> { action.accept(a); return null; };
    }
    private static <A extends NBTCompound,R> R scope(A root, Function<? super A,R> action, Runnable commit) {
        try {
            R result = action.apply(root);
            if (result instanceof ReadableNBT || result instanceof ReadableNBTList<?> || result instanceof NBTProxy)
                throw new NbtApiException("NBT references cannot escape the callback");
            if (commit != null) commit.run();
            return result;
        } finally { root.setClosed(); }
    }
    private static <R> R edit(NBTCompound target, Function<ReadWriteNBT,R> action) {
        var buffer = new NBTContainer(target.getCompound());
        return scope(buffer, action, () -> target.setCompound(buffer.getCompound()));
    }
    public static ReadableNBT readNbt(ItemStack s) { return new NBTItem(s.clone(), false, true, false); }
    public static <R> R get(ItemStack s, Function<ReadableItemNBT,R> f) { return scope(new NBTItem(s, false, true, false), f, null); }
    public static <R> R get(Entity e, Function<ReadableNBT,R> f) { return scope(new NBTEntity(e, true), f, null); }
    public static <R> R get(BlockState b, Function<ReadableNBT,R> f) { return scope(new NBTTileEntity(b, true), f, null); }
    public static void get(ItemStack s, Consumer<ReadableItemNBT> f) { get(s, run(f)); }
    public static void get(Entity e, Consumer<ReadableNBT> f) { get(e, run(f)); }
    public static void get(BlockState b, Consumer<ReadableNBT> f) { get(b, run(f)); }
    public static <R> R modify(ItemStack s, Function<ReadWriteItemNBT,R> f) {
        var item = new NBTItem(s, false, false, true);
        return scope(item, f, item::finalizeChanges);
    }
    public static <R> R modify(Entity e, Function<ReadWriteNBT,R> f) { return edit(new NBTEntity(e), f); }
    public static <R> R modify(BlockState b, Function<ReadWriteNBT,R> f) { return edit(new NBTTileEntity(b), f); }
    public static void modify(ItemStack s, Consumer<ReadWriteItemNBT> f) { modify(s, run(f)); }
    public static void modify(Entity e, Consumer<ReadWriteNBT> f) { modify(e, run(f)); }
    public static void modify(BlockState b, Consumer<ReadWriteNBT> f) { modify(b, run(f)); }

    public static <R> R modifyComponents(ItemStack s, Function<ReadWriteNBT,R> f) {
        var item = NBTItem.convertItemtoNBT(s);
        return scope(item, n -> f.apply(n.getOrCreateCompound("components")), () -> s.setItemMeta(itemStackFromNBT(item).getItemMeta()));
    }
    public static <R> R getComponents(ItemStack s, Function<ReadableNBT,R> f) {
        return scope(NBTItem.convertItemtoNBT(s), n -> f.apply(n.getOrCreateCompound("components")), null);
    }
    public static void modifyComponents(ItemStack s, Consumer<ReadWriteNBT> f) { modifyComponents(s, run(f)); }
    public static void getComponents(ItemStack s, Consumer<ReadableNBT> f) { getComponents(s, run(f)); }
    public static <R> R getPersistentData(Entity e, Function<ReadableNBT,R> f) {
        return scope(new NBTPersistentDataContainer(e.getPersistentDataContainer(), true), f, null);
    }
    public static <R> R modifyPersistentData(Entity e, Function<ReadWriteNBT,R> f) {
        return edit(new NBTPersistentDataContainer(e.getPersistentDataContainer()), f);
    }
    public static <R> R getPersistentData(BlockState b, Function<ReadableNBT,R> f) {
        return get(b, n -> { var p = n.getCompound("PublicBukkitValues"); return f.apply(p == null ? createNBTObject() : p); });
    }
    public static <R> R modifyPersistentData(BlockState b, Function<ReadWriteNBT,R> f) {
        return modify(b, n -> { return f.apply(n.getOrCreateCompound("PublicBukkitValues")); });
    }
    public static void modifyPersistentData(Entity e, Consumer<ReadWriteNBT> f) { modifyPersistentData(e, run(f)); }
    public static void modifyPersistentData(BlockState b, Consumer<ReadWriteNBT> f) { modifyPersistentData(b, run(f)); }

    private static <R> R chunk(Chunk chunk, Block block, boolean write, Function<? super ReadWriteNBT,R> f) {
        var target = new NBTChunk(chunk).getPersistentDataContainer();
        var data = new NBTContainer(target.getCompound());
        if (!write) data.setReadOnly(true);
        return scope(data, root -> {
            if (block == null) return f.apply(root);
            String key = String.join("_", Integer.toString(block.getX()), Integer.toString(block.getY()), Integer.toString(block.getZ()));
            var group = write ? root.getOrCreateCompound("blocks") : root.getCompound("blocks");
            var child = group == null ? null : write ? group.getOrCreateCompound(key) : group.getCompound(key);
            R result = f.apply(child == null ? new NBTContainer().setReadOnly(true) : child);
            if (write && child.isEmpty()) {
                group.removeKey(key);
                if (group.isEmpty()) root.removeKey("blocks");
            }
            return result;
        }, write ? () -> target.setCompound(data.getCompound()) : null);
    }
    public static <R> R readAndGetChunkPDC(Chunk c, Function<ReadableNBT,R> f) { return chunk(c, null, false, f); }
    public static <R> R readAndGetChunkPDC(Block b, Function<ReadableNBT,R> f) { return chunk(b.getChunk(), b, false, f); }
    public static <R> R modifyAndGetChunkPDC(Chunk c, Function<ReadWriteNBT,R> f) { return chunk(c, null, true, f); }
    public static <R> R modifyAndGetChunkPDC(Block b, Function<ReadWriteNBT,R> f) { return chunk(b.getChunk(), b, true, f); }
    public static void readChunkPDC(Chunk c, Consumer<ReadableNBT> f) { readAndGetChunkPDC(c, run(f)); }
    public static void readChunkPDC(Block b, Consumer<ReadableNBT> f) { readAndGetChunkPDC(b, run(f)); }
    public static void modifyChunkPDC(Chunk c, Consumer<ReadWriteNBT> f) { modifyAndGetChunkPDC(c, run(f)); }
    public static void modifyChunkPDC(Block b, Consumer<ReadWriteNBT> f) { modifyAndGetChunkPDC(b, run(f)); }

    public static ReadWriteNBT gameProfileToNBT(GameProfile p) { return NBTGameProfile.toNBT(p); }
    public static GameProfile gameProfileFromNBT(ReadableNBT n) { return NBTGameProfile.fromNBT((NBTCompound)n); }
    public static ReadWriteNBT itemStackToNBT(ItemStack s) { return NBTItem.convertItemtoNBT(s); }
    public static ItemStack itemStackFromNBT(ReadableNBT n) { return NBTItem.convertNBTtoItem((NBTCompound)n); }
    public static ReadWriteNBT itemStackArrayToNBT(ItemStack[] a) { return NBTItem.convertItemArraytoNBT(a); }
    public static ItemStack[] itemStackArrayFromNBT(ReadableNBT n) { return NBTItem.convertNBTtoItemArray((NBTCompound)n); }
    public static ReadWriteNBT createNBTObject() { return new NBTContainer(); }
    public static ReadWriteNBT parseNBT(String s) { return new NBTContainer(s); }
    public static ReadWriteNBT readNBT(InputStream in) { return new NBTContainer(in); }
    public static ReadWriteNBT wrapNMSTag(Object tag) { return new NBTContainer(tag); }
    public static NBTFileHandle getFileHandle(File file) throws IOException { return new NBTFile(file); }
    public static ReadWriteNBT readFile(File file) throws IOException { return NBTFile.readFrom(file); }
    public static void writeFile(File file, ReadWriteNBT n) throws IOException { NBTFile.saveTo(file, (NBTCompound)n); }

    private static <X extends NBTProxy> X view(ReadableNBT data, Class<X> type) {
        return new ProxyBuilder<>((ReadWriteNBT)data, type).readOnly().build();
    }
    private static <X extends NBTProxy,R> Function<ReadWriteNBT,R> proxy(Class<X> type, Function<X,R> action) {
        return n -> action.apply(new ProxyBuilder<>(n, type).build());
    }
    public static <X extends NBTProxy> X readNbt(ItemStack s, Class<X> t) { return view(readNbt(s), t); }
    public static <X extends NBTProxy> X readNbt(Entity e, Class<X> t) { return view(new NBTEntity(e, true), t); }
    public static <X extends NBTProxy> X readNbt(BlockState b, Class<X> t) { return view(new NBTTileEntity(b, true), t); }
    public static <R,X extends NBTProxy> R modify(ItemStack s, Class<X> t, Function<X,R> f) { return modify(s, proxy(t,f)::apply); }
    public static <R,X extends NBTProxy> R modify(Entity e, Class<X> t, Function<X,R> f) { return modify(e, proxy(t,f)); }
    public static <R,X extends NBTProxy> R modify(BlockState b, Class<X> t, Function<X,R> f) { return modify(b, proxy(t,f)); }
    public static <X extends NBTProxy> void modify(ItemStack s, Class<X> t, Consumer<X> f) { modify(s,t,run(f)); }
    public static <X extends NBTProxy> void modify(Entity e, Class<X> t, Consumer<X> f) { modify(e,t,run(f)); }
    public static <X extends NBTProxy> void modify(BlockState b, Class<X> t, Consumer<X> f) { modify(b,t,run(f)); }
}
