package dev.geco.gsit.mcv.v26_3.entity;

import org.bukkit.Location;
import org.bukkit.entity.*;

// VersionService probes this class before loading the factory.
public final class SeatEntity {
    private SeatEntity() {}
    public static ArmorStand mount(Location at, Entity passenger) {
        ArmorStand stand = (ArmorStand)at.getWorld().spawnEntity(at,EntityType.ARMOR_STAND);
        if (stand == null) return null;
        boolean mounted = false;
        try {
            stand.setGravity(false);
            stand.setInvisible(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setMarker(true);
            stand.setPersistent(false);
            mounted = stand.addPassenger(passenger);
            return mounted ? stand : null;
        } finally {
            if (!mounted) stand.remove();
        }
    }
}
