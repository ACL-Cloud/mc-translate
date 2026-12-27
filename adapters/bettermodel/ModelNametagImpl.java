package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.*;

final class ModelNametagImpl implements ModelNametag {
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private boolean always;
    private Component name;
    private Location at;
    public void alwaysVisible(boolean value) { always=value; viewers.clear(); }
    public void component(Component value) { name=value; viewers.clear(); }
    public void teleport(PlatformLocation location) {
        at = ((BukkitLocation)location).source().clone();
        at.setPitch(0); at.setYaw(0);
        for (Player p : at.getWorld().getPlayers()) if (viewers.contains(p.getUniqueId())) Packets.send(p,Packets.teleport(id,at,null,0,false));
    }
    public void send(PlatformPlayer viewer) {
        Player p = ((BukkitPlayer)viewer).source();
        if (at==null || !viewers.add(viewer.uuid())) return;
        Packets.bundle(p,List.of(Packets.add(id,uuid,EntityType.TEXT_DISPLAY,at,0,0,null),
            new Packets.Meta(id).bits(15,3).component(23,name).bits(27,always ? 3 : 1).build()));
    }
    public void remove(PacketBundler packets) { viewers.clear(); PacketBundlerImpl.add(packets,Packets.remove(id)); }
}
