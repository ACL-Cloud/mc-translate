package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import kr.toxicity.model.api.tracker.EntityTracker;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.*;

final class ModelNametagImpl implements ModelNametag {
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    private final Map<UUID,Player> viewers = new ConcurrentHashMap<>();
    private boolean always;
    private Component name;
    private Location at;
    private byte[] metadata() {
        return new Packets.Meta(id).bits(15,3).integer(10,2).component(23,name).bits(27,always ? 3 : 1).build();
    }
    private void update() {
        byte[] data = metadata();
        viewers.values().forEach(p -> Packets.send(p,data));
    }
    public void alwaysVisible(boolean value) { always=value; update(); }
    public void component(Component value) { name=value; update(); }
    public void teleport(PlatformLocation location) {
        var next = ((BukkitLocation)location).source().clone();
        next.setPitch(0); next.setYaw(0);
        if (next.equals(at)) return;
        at=next;
        var packet = Packets.teleport(id,at,null,0,false);
        viewers.values().forEach(p -> Packets.send(p,packet));
    }
    private void sync(EntityTracker tracker,RenderedBone bone) {
        if (viewers.isEmpty()) return;
        viewers.entrySet().removeIf(entry -> {
            if (entry.getValue().isOnline() && tracker.isSpawned(entry.getKey())) return false;
            Packets.send(entry.getValue(),Packets.remove(id));
            return true;
        });
        if (viewers.isEmpty()) return;
        move(tracker,bone);
        tracker.location().taskLater(2,() -> sync(tracker,bone));
    }
    private void move(EntityTracker tracker,RenderedBone bone) {
        var pos = bone.worldPosition();
        teleport(tracker.location().add(pos.x,pos.y,pos.z));
    }
    void follow(EntityTracker tracker,RenderedBone bone,PlatformPlayer viewer) {
        boolean start = viewers.isEmpty();
        move(tracker,bone);
        send(viewer);
        if (start) tracker.location().taskLater(2,() -> sync(tracker,bone));
    }
    public void send(PlatformPlayer viewer) {
        Player p = ((BukkitPlayer)viewer).source();
        if (at==null || viewers.put(viewer.uuid(),p)==p) return;
        Packets.bundle(p,List.of(Packets.add(id,uuid,EntityType.TEXT_DISPLAY,at,0,0,null),metadata()));
    }
    public void remove(PacketBundler packets) { PacketBundlerImpl.add(packets,Packets.remove(id)); }
}
