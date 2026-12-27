package dev.geco.gsit.mcv.v26_3.entity;

import nativehost.Packets;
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
            if (!mounted) return null;
            // MockBukkit keeps the marker flag locally. Apply it to the real mount on the client too.
            int id = stand.getEntityId();
            var updates = java.util.List.of(new Packets.Meta(id).bits(0,32).bool(5,true).bits(15,16).build(),
                Packets.passengers(id,passenger.getEntityId()));
            for (Player viewer : at.getWorld().getPlayers()) {
                if (viewer.canSee(passenger) && viewer.getLocation().distanceSquared(at) < 128*128)
                    Packets.bundle(viewer,updates);
            }
            return stand;
        } finally {
            if (!mounted) stand.remove();
        }
    }
}
