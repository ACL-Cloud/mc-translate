import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import nativehost.Nbt;
import nativehost.PlayerFile;
import org.bukkit.*;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.MockBukkit;

public class PlayerFileTest {
    static void check(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }
    static Map<String,Object> read(Path file) throws IOException {
        try (var in = new GZIPInputStream(Files.newInputStream(file))) {
            return Nbt.decode(in.readAllBytes(),true);
        }
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("player-file-");
        var server = MockBukkit.mock();
        try {
            server.addSimpleWorld("overworld");
            UUID id = UUID.randomUUID();
            Path file = Files.copy(Path.of(args[0]),dir.resolve(id+".dat"));
            var data = new PlayerFile(dir,id);
            check(data.location().getX()==100.5 && data.respawnLocation()==null,"sample position");
            check(data.gameMode()==GameMode.SURVIVAL,"sample game mode");
            var root = read(file);
            root.put("future",Map.of("numbers",new long[]{1,2,3}));
            root.put("respawn",Map.of("pos",new int[]{12,34,56},"yaw",23f));
            var unknown = Map.of("Slot",(byte)99,"id","future:item");
            root.put("Inventory",List.of(unknown,Map.of("Slot",(byte)3,"id","minecraft:stone","count",2,"extra",9)));
            try (var out = new GZIPOutputStream(Files.newOutputStream(file))) {
                out.write(Nbt.encode(root,true));
            }
            data = new PlayerFile(dir,id);
            check(data.respawnLocation().getBlockZ()==56 && data.respawnLocation().getYaw()==23,"respawn");
            var other = new PlayerFile(dir,id);
            var items = data.inventory();
            items[3].setAmount(4);
            items[36] = new ItemStack(Material.IRON_BOOTS);
            items[40] = new ItemStack(Material.SHIELD);
            items[42] = new ItemStack(Material.SADDLE);
            data.saveInventory(items);
            var ender = other.enderChest();
            ender[26] = new ItemStack(Material.APPLE,5);
            other.saveEnderChest(ender);
            var again = new PlayerFile(dir,id);
            check(Arrays.equals(items,again.inventory()) && Arrays.equals(ender,again.enderChest()),"both inventories");
            var saved = read(file);
            root.forEach((k,v) -> {
                if (!Set.of("Inventory","EnderItems","equipment").contains(k)) check(Nbt.equal(v,saved.get(k)),k);
            });
            var entries = (List<?>)saved.get("Inventory");
            check(Nbt.equal(entries.getFirst(),unknown) && ((Map<?,?>)entries.get(1)).get("extra").equals(9),"unknown tags");
            check(((Map<?,?>)entries.get(3)).get("Slot").equals((byte)-106),"offhand slot");
            items[40] = null;
            again.saveInventory(items);
            check(new PlayerFile(dir,id).inventory()[40]==null,"clear both equipment copies");
            items[40] = new ItemStack(Material.APPLE);
            try { data.saveInventory(items); throw new AssertionError("stale edit accepted"); }
            catch (IOException expected) { check(expected.getMessage().contains("Concurrent"),"conflict"); }

            var left = new PlayerFile(dir,id);
            var right = new PlayerFile(dir,id);
            var l = left.inventory();
            var r = right.inventory();
            l[1] = new ItemStack(Material.BOOK);
            left.saveInventory(l);
            r[2] = new ItemStack(Material.PAPER);
            right.saveInventory(r);
            r[2].setAmount(2);
            right.saveInventory(r);
            check(new PlayerFile(dir,id).inventory()[1].equals(l[1]),"repeated disjoint edits");

            UUID fresh = UUID.randomUUID();
            var empty = new PlayerFile(dir,fresh);
            empty.saveInventory(empty.inventory());
            check(Files.notExists(dir.resolve(fresh+".dat")),"no write on view");
            empty.saveEnderChest(ender);
            check(Arrays.equals(ender,new PlayerFile(dir,fresh).enderChest()),"new player");
            UUID online = server.addPlayer().getUniqueId();
            try { new PlayerFile(dir,online).saveEnderChest(ender); throw new AssertionError("online edit accepted"); }
            catch (IOException expected) { check(Files.notExists(dir.resolve(online+".dat")),"online write"); }
            System.out.println("PlayerFileTest OK");
        } finally {
            MockBukkit.unmock();
            try (var paths = Files.list(dir)) {
                for (Path path : paths.toList()) Files.delete(path);
            }
            Files.delete(dir);
        }
    }
}
