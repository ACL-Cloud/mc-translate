package nativehost;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapView;
import org.mockbukkit.mockbukkit.map.MapViewMock;

/** Maps plugins draw: shown to those who carry one or stand near a frame that holds one, as the original server does. */
final class Maps {
    private static final int NEAR = 64;
    private static final Map<Player, Map<Integer, Integer>> SENT = new java.util.WeakHashMap<>();
    private static final Map<Player, Set<Integer>> FRAMED = new java.util.WeakHashMap<>();
    private static final Map<Integer, String> SAVED = new HashMap<>();
    private Maps() {}

    static void tick(Map<Integer, MapViewMock> all) {
        if (Main.ticks % 5 != 0 || all.isEmpty()) return;
        boolean frames = Main.ticks % 40 == 0;
        if (frames) save(all);
        if (all.values().stream().allMatch(v -> v.getRenderers().isEmpty())) return;
        for (Player p : Host.server.getOnlinePlayers()) {
            Set<Integer> seen = new HashSet<>();
            for (ItemStack s : p.getInventory().getContents()) add(seen, s);
            if (frames) {
                Set<Integer> near = new HashSet<>();
                for (Entity e : p.getWorld().getNearbyEntities(p.getLocation(), NEAR, NEAR, NEAR, e -> e instanceof ItemFrame)) add(near, ((ItemFrame) e).getItem());
                FRAMED.put(p, near);
            }
            seen.addAll(FRAMED.getOrDefault(p, Set.of()));
            for (int id : seen) if (all.get(id) instanceof MapViewMock v && !v.getRenderers().isEmpty()) show((NView) p, v, false);
        }
    }

    private static void add(Set<Integer> to, ItemStack s) {
        if (s != null && s.getType() == org.bukkit.Material.FILLED_MAP && s.getItemMeta() instanceof MapMeta m && m.hasMapId()) to.add(m.getMapId());
    }

    /** Sends a map when it is not the one the player has already. */
    static void show(NView p, MapViewMock view, boolean again) {
        var cursors = new org.bukkit.map.MapCursorCollection();
        byte[] colors = view.draw(p, cursors);
        List<Packets.Icon> icons = new ArrayList<>();
        for (int i = 0; i < cursors.size(); i++) {
            var c = cursors.getCursor(i);
            if (c.isVisible()) icons.add(new Packets.Icon(c.getRawType(), c.getX(), c.getY(), c.getDirection(), c.caption()));
        }
        int now = 31 * Arrays.hashCode(colors) + icons.hashCode();
        Integer was = SENT.computeIfAbsent(p, x -> new HashMap<>()).put(view.getId(), now);
        if (again || was == null || was != now) p.send(Packets.map(view.getId(), view.getScale().getValue(), view.isLocked(), icons, 0, 0, 128, 128, colors));
    }

    private static Path file() { return Main.pluginsDir.toPath().resolve(".translated/maps.txt"); }

    /** The number after the last one, with the maps of the runs before in `all`. */
    static int load(Map<Integer, MapViewMock> all) {
        int next = 0;
        try {
            if (Files.exists(file())) for (String l : Files.readAllLines(file())) {
                String[] a = l.split(" ", 7);
                int id = Integer.parseInt(a[0]);
                MapViewMock v = new MapViewMock(Host.server.getWorld(a[6]), id);
                v.setScale(MapView.Scale.values()[Integer.parseInt(a[1])]);
                v.setCenterX(Integer.parseInt(a[2])); v.setCenterZ(Integer.parseInt(a[3]));
                v.setLocked(a[4].equals("true")); v.setTrackingPosition(a[5].equals("true"));
                all.put(id, v); SAVED.put(id, l); next = Math.max(next, id + 1);
            }
        } catch (IOException | RuntimeException e) { Main.log.log(Level.WARNING, "The list of maps could not be read", e); }
        return next;
    }

    static void save(Map<Integer, MapViewMock> all) {
        Map<Integer, String> now = new java.util.TreeMap<>();
        // The world of an old map may not be loaded yet.
        all.forEach((id, v) -> now.put(id, v.getWorld() == null && SAVED.containsKey(id) ? SAVED.get(id) : id + " " + v.getScale().ordinal() + " " + v.getCenterX() + " " + v.getCenterZ() + " " + v.isLocked() + " " + v.isTrackingPosition() + " " + (v.getWorld() == null ? "" : v.getWorld().getName())));
        if (now.equals(SAVED)) return;
        try {
            Files.createDirectories(file().getParent());
            Path part = file().resolveSibling("maps.txt.part");
            Files.write(part, now.values(), StandardCharsets.UTF_8);
            Files.move(part, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            SAVED.clear(); SAVED.putAll(now);
        } catch (IOException e) { Main.log.log(Level.WARNING, "The list of maps could not be written", e); }
    }
}
