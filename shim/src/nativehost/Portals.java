package nativehost;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

/** The other side of a nether portal a plugin leads to a world of its choice: the server only finds that of its own destination. */
final class Portals {
    private Portals() {}

    /** Where one arrives: the portal that is there, or a new one on the ground. Null: none may be made. */
    static Location exit(Location to, boolean create) {
        World w = to.getWorld();
        int x = to.getBlockX(), z = to.getBlockZ(), ground = Math.max(w.getHighestBlockYAt(x, z) + 1, w.getMinHeight() + 1);
        for (int y = ground; y >= ground - 7 && y >= w.getMinHeight(); y--) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (w.getBlockAt(x + dx, y, z + dz).getType() == Material.NETHER_PORTAL) {
                while (w.getBlockAt(x + dx, y - 1, z + dz).getType() == Material.NETHER_PORTAL) y--;
                return new Location(w, x + dx + .5, y, z + dz + .5, to.getYaw(), to.getPitch());
            }
        if (!create) return null;
        BlockData door = Material.NETHER_PORTAL.createBlockData("[axis=x]");
        for (int dx = -1; dx <= 2; dx++) for (int dy = -1; dy <= 3; dy++) if (dx < 0 || dx > 1 || dy < 0 || dy > 2) w.getBlockAt(x + dx, ground + dy, z).setType(Material.OBSIDIAN, false);
        for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) w.getBlockAt(x + dx, ground + dy, z).setBlockData(door, false);
        return new Location(w, x + 1, ground, z + .5, to.getYaw(), to.getPitch());
    }
}
