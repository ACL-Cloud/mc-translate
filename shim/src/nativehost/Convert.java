package nativehost;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

/** Text, places and items on the link. */
public final class Convert {
    private Convert() {}

    static String json(Component c) { return GsonComponentSerializer.gson().serialize(c); }
    static Component text(Object json) { return GsonComponentSerializer.gson().deserialize((String) json); }
    static double d(Object o) { return ((Number) o).doubleValue(); }
    static float f(Object o) { return ((Number) o).floatValue(); }
    static int i(Object o) { return ((Number) o).intValue(); }
    static boolean b(Object o) { return (Boolean) o; }
    @SuppressWarnings("unchecked") static List<Object> list(Object o) { return (List<Object>) o; }

    static List<Object> place(Location l) {
        return List.of(l.getWorld() == null ? "" : l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
    }

    static Location place(Object o) {
        List<Object> l = list(o);
        World w = Host.server.getWorld((String) l.get(0));
        return new Location(w, d(l.get(1)), d(l.get(2)), d(l.get(3)), f(l.get(4)), f(l.get(5)));
    }

    /** key, count, damage, name, lore, enchantments, glint, model: null when empty. */
    static Object item(ItemStack s) {
        if (s == null || s.getType() == Material.AIR || s.getAmount() <= 0) return null;
        List<Object> o = new ArrayList<>();
        o.add(s.getType().getKey().toString());
        o.add(s.getAmount());
        int damage = 0;
        String name = null;
        List<Object> lore = new ArrayList<>(), ench = new ArrayList<>();
        Boolean glint = null;
        if (s.hasItemMeta()) {
            ItemMeta m = s.getItemMeta();
            if (m instanceof Damageable dm) damage = dm.getDamage();
            if (m.hasDisplayName()) name = json(m.displayName());
            if (m.hasLore()) for (Component c : m.lore()) lore.add(json(c));
            if (m.hasEnchantmentGlintOverride()) glint = m.getEnchantmentGlintOverride();
            for (Map.Entry<Enchantment, Integer> e : m.getEnchants().entrySet()) ench.add(List.of(e.getKey().getKey().toString(), e.getValue()));
        }
        o.add(damage);
        o.add(name);
        o.add(lore);
        o.add(ench);
        o.add(glint);
        return o;
    }

    static ItemStack item(Object v) {
        if (v == null) return null;
        List<Object> o = list(v);
        Material mat = Material.matchMaterial((String) o.get(0));
        if (mat == null || mat == Material.AIR) return null;
        ItemStack s = new ItemStack(mat, i(o.get(1)));
        List<Object> lore = list(o.get(4)), ench = list(o.get(5));
        if (i(o.get(2)) == 0 && o.get(3) == null && lore.isEmpty() && ench.isEmpty() && o.get(6) == null) return s;
        ItemMeta m = s.getItemMeta();
        if (i(o.get(2)) != 0 && m instanceof Damageable dm) dm.setDamage(i(o.get(2)));
        if (o.get(3) != null) m.displayName(text(o.get(3)));
        if (!lore.isEmpty()) m.lore(lore.stream().map(Convert::text).toList());
        for (Object e : ench) {
            List<Object> p = list(e);
            Enchantment en = Registry.ENCHANTMENT.get(NamespacedKey.fromString((String) p.get(0)));
            if (en != null) m.addEnchant(en, i(p.get(1)), true);
        }
        if (o.get(6) != null) m.setEnchantmentGlintOverride((Boolean) o.get(6));
        s.setItemMeta(m);
        return s;
    }

    static String low(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
}
