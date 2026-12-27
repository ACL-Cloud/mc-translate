package nativehost;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;

/** Text, places and items on the link. */
public final class Convert {
    private Convert() {}

    static String json(Component c) { return GsonComponentSerializer.gson().serialize(c); }
    static Component text(Object json) { return GsonComponentSerializer.gson().deserialize((String) json); }
    static double d(Object o) { return ((Number) o).doubleValue(); }
    static float f(Object o) { return ((Number) o).floatValue(); }
    static int i(Object o) { return ((Number) o).intValue(); }
    static boolean b(Object o) { return Boolean.TRUE.equals(o); }
    @SuppressWarnings("unchecked") static List<Object> list(Object o) { return (List<Object>) o; }

    static List<Object> place(Location l) {
        return List.of(l.getWorld() == null ? "" : l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    static Location place(Object o) {
        List<Object> l = list(o);
        World w = Host.server.getWorld((String) l.get(0));
        return new Location(w, d(l.get(1)), d(l.get(2)), d(l.get(3)), f(l.get(4)), f(l.get(5)));
    }

    public static Object item(ItemStack s) {
        if (s == null || s.getType().isAir() || s.getAmount() <= 0) return null;
        var root = ItemData.save(s);
        return root.containsKey("components") ? Nbt.bytes(root) : List.of(root.get("id"), s.getAmount());
    }

    public static ItemStack item(Object v) {
        if (v == null) return null;
        if (v instanceof byte[] bytes) return ItemData.load(Nbt.compound(bytes));
        var pair = list(v);
        return ItemData.load(Map.of("id", pair.get(0), "count", pair.get(1)));
    }

    static String low(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
}
