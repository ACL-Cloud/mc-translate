package nativehost;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.bukkit.*;
import org.bukkit.inventory.ItemStack;

/** Pumpkin player data. Only changed slots are patched into the latest file. */
public final class PlayerFile {
    private static final String[] EQUIPMENT = {"feet","legs","chest","head","offhand","body","saddle"};
    private static Path directory;
    private final Path path;
    private final UUID id;
    private Map<String,Object> root;

    static void open(File container) {
        directory = container.toPath().resolve("world/players/data");
    }

    public static PlayerFile load(UUID id) throws IOException {
        return new PlayerFile(directory,id);
    }

    public PlayerFile(Path directory, UUID id) throws IOException {
        this.id = id;
        path = directory.resolve(id + ".dat");
        root = read();
    }

    private Map<String,Object> read() throws IOException {
        if (Files.notExists(path)) return new LinkedHashMap<>();
        try (var file = Files.newInputStream(path); var in = new GZIPInputStream(file)) {
            return Nbt.decode(in.readAllBytes(),true);
        }
    }

    private Number number(String key, Number fallback) {
        return root.get(key) instanceof Number n ? n : fallback;
    }
    public int level() { return number("XpLevel",0).intValue(); }
    public int totalExperience() { return number("XpTotal",0).intValue(); }
    public float experience() { return number("XpP",0).floatValue(); }
    public float health() { return number("Health",20).floatValue(); }
    public int foodLevel() { return number("foodLevel",20).intValue(); }
    public float saturation() { return number("foodSaturationLevel",5).floatValue(); }
    public GameMode gameMode() { return GameMode.getByValue(number("playerGameType",0).intValue()); }

    private static World world(Object dimension) {
        String key = dimension == null ? "minecraft:overworld" : dimension.toString();
        for (World w : Bukkit.getWorlds())
            if (w.getKey().toString().equals(key) || w.getName().equals(key)) return w;
        return null;
    }
    private static float angle(Object value) { return value instanceof Number n ? n.floatValue() : 0; }

    public Location location() {
        if (!(root.get("Pos") instanceof List<?> p) || p.size()<3 ||
            !(p.get(0) instanceof Number x) || !(p.get(1) instanceof Number y) || !(p.get(2) instanceof Number z)) return null;
        var rotation = root.get("Rotation") instanceof List<?> r && r.size()>=2 ? r : List.of(0,0);
        return new Location(world(root.get("Dimension")),x.doubleValue(),y.doubleValue(),z.doubleValue(),
                angle(rotation.get(0)),angle(rotation.get(1)));
    }

    public Location respawnLocation() {
        if (root.get("respawn") instanceof Map<?,?> spawn && spawn.get("pos") instanceof int[] p && p.length==3)
            return new Location(world(spawn.get("dimension")),p[0],p[1],p[2],angle(spawn.get("yaw")),angle(spawn.get("pitch")));
        if (root.get("SpawnX") instanceof Number x && root.get("SpawnY") instanceof Number y && root.get("SpawnZ") instanceof Number z)
            return new Location(world(root.get("SpawnDimension")),x.intValue(),y.intValue(),z.intValue(),angle(root.get("SpawnAngle")),0);
        return null;
    }

    private static int index(Object entry, boolean ender) {
        if (!(entry instanceof Map<?,?> m) || !(m.get("Slot") instanceof Number n)) return -1;
        int k = n.intValue();
        if (ender) return k>=0 && k<27 ? k : -1;
        if (k>=100 && k<=103) return k-64;
        if (k==-106) return 40;
        return k>=0 && k<=40 ? k : -1;
    }

    @SuppressWarnings("unchecked")
    private static Map<String,Object> item(Object raw) throws IOException {
        if (!(raw instanceof Map)) throw new IOException("Malformed item");
        return (Map<String,Object>)raw;
    }

    private static ItemStack[] contents(Map<String,Object> data, boolean ender) throws IOException {
        ItemStack[] out = new ItemStack[ender ? 27 : 43];
        Object entries = data.getOrDefault(ender ? "EnderItems" : "Inventory",List.of());
        if (!(entries instanceof List<?> list)) throw new IOException("Malformed inventory");
        try {
            for (Object entry : list) {
                int k = index(entry,ender);
                if (k>=0) out[k] = ItemData.load(item(entry));
            }
            if (!ender) {
                var equipment = item(data.getOrDefault("equipment",Map.of()));
                for (int i=0;i<EQUIPMENT.length;i++) {
                    Object entry = equipment.get(EQUIPMENT[i]);
                    if (entry!=null && !item(entry).isEmpty()) out[36+i] = ItemData.load(item(entry));
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Cannot decode player inventory",e);
        }
        return out;
    }

    /** Storage, armour, off-hand, body and saddle in Bukkit order. */
    public ItemStack[] inventory() throws IOException { return contents(root,false); }
    public ItemStack[] enderChest() throws IOException { return contents(root,true); }
    public void saveInventory(ItemStack[] items) throws IOException { save(items,false); }
    public void saveEnderChest(ItemStack[] items) throws IOException { save(items,true); }

    private static Map<String,Object> encode(ItemStack stack, Object previous) throws IOException {
        var result = ItemData.save(stack);
        if (previous!=null) {
            var old = item(previous);
            if (Objects.equals(old.get("id"),result.get("id")))
                old.forEach((key,value) -> { if (!key.equals("components")) result.putIfAbsent(key,value); });
        }
        return result;
    }

    private void checkOffline() throws IOException {
        if (Bukkit.getPlayer(id)!=null) throw new IOException("Player is online");
    }

    private static void patch(Map<String,Object> data, boolean ender, ItemStack[] before, ItemStack[] items) throws IOException {
        String key = ender ? "EnderItems" : "Inventory";
        var entries = new ArrayList<Object>((List<?>)data.getOrDefault(key,List.of()));
        for (int i=0;i<items.length;i++) {
            ItemStack stack = items[i]==null || items[i].isEmpty() ? null : items[i];
            if (Objects.equals(before[i],stack)) continue;
            // Pumpkin reads equipment after Inventory and writes both representations.
            if (i>=36) {
                var equipment = item(data.computeIfAbsent("equipment", ignored -> new LinkedHashMap<>()));
                String name = EQUIPMENT[i-36];
                if (stack==null) equipment.remove(name);
                else equipment.put(name,encode(stack,equipment.get(name)));
                if (i>40) continue;
            }
            Object previous = null;
            for (var it=entries.iterator();it.hasNext();) {
                var entry = it.next();
                if (index(entry,ender)==i) { previous = entry; it.remove(); }
            }
            if (stack!=null) {
                var encoded = encode(stack,previous);
                encoded.put("Slot",(byte)(i==40 ? -106 : i>=36 ? i+64 : i));
                entries.add(encoded);
            }
        }
        data.put(key,entries);
    }

    private void save(ItemStack[] items, boolean ender) throws IOException {
        synchronized (PlayerFile.class) {
            checkOffline();
            ItemStack[] before = contents(root,ender);
            if (items.length!=before.length) throw new IllegalArgumentException("Invalid inventory size");
            var latest = read();
            var current = contents(latest,ender);
            boolean changed = false;
            for (int i=0;i<items.length;i++) {
                ItemStack stack = items[i]==null || items[i].isEmpty() ? null : items[i];
                if (Objects.equals(before[i],stack)) continue;
                if (!Objects.equals(before[i],current[i])) throw new IOException("Concurrent edit to slot " + i);
                changed = true;
            }
            if (!changed) return;
            patch(latest,ender,before,items);
            // Keep the caller's snapshot separate. A second save from this view must
            // not revert changes another viewer made to untouched slots.
            var snapshot = new LinkedHashMap<>(root);
            if (!ender && root.containsKey("equipment"))
                snapshot.put("equipment",new LinkedHashMap<>(item(root.get("equipment"))));
            patch(snapshot,ender,before,items);
            Files.createDirectories(path.getParent());
            Path tmp = Files.createTempFile(path.getParent(),id.toString(),".tmp");
            try {
                try (var out = new GZIPOutputStream(Files.newOutputStream(tmp))) {
                    out.write(Nbt.encode(latest,true));
                }
                checkOffline();
                Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                root = snapshot;
            } finally {
                Files.deleteIfExists(tmp);
            }
        }
    }
}
