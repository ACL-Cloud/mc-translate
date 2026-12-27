package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.*;
import kr.toxicity.model.api.bone.BoneMovement;
import kr.toxicity.model.api.bone.BonePosition;
import kr.toxicity.model.api.tracker.EntityProperty;
import org.joml.Vector3f;

final class ModelNametagImpl implements ModelNametag {
    private final int id = Packets.nextId();
    private final UUID uuid = UUID.randomUUID();
    private final RenderedBone bone;
    private final BoneMovement movement = new BoneMovement();
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private final Map<UUID,byte[]> shown = new ConcurrentHashMap<>();
    private boolean always;
    private Component name;
    private PlatformLocation location;

    ModelNametagImpl(RenderedBone bone) { this.bone = bone; }

    private byte[] metadata() {
        return new Packets.Meta(id).bits(15,3).integer(10,2).component(23,name).bits(27,always ? 3 : 1).build();
    }
    public void alwaysVisible(boolean value) { always=value; }
    public void component(Component value) { name=value; }
    public void teleport(PlatformLocation value) { location=value; }
    /** Asked by the tracker of the model for every player near it. */
    public void send(PlatformPlayer viewer) {
        if (location==null || name==null || name.equals(Component.empty())) return;
        Player p = ((BukkitPlayer)viewer).source();
        if (always || EntityProperty.isCustomNameVisible(viewer,location)) {
            var pos = bone.worldPosition(new BonePosition(new Vector3f(),bone.getGroup().getHitboxPosition().localOffset(),viewer.uuid()),movement);
            var at = ((BukkitLocation)location).source().clone().add(pos.x,pos.y,pos.z);
            at.setYaw(0); at.setPitch(0);
            byte[] data = metadata();
            if (viewers.add(viewer.uuid())) Packets.bundle(p,List.of(Packets.add(id,uuid,EntityType.TEXT_DISPLAY,at,0,0,null),data));
            else {
                Packets.send(p,Packets.teleport(id,at,null,0,false));
                if (!Arrays.equals(data,shown.get(viewer.uuid()))) Packets.send(p,data);
            }
            shown.put(viewer.uuid(),data);
        } else if (viewers.remove(viewer.uuid())) {
            shown.remove(viewer.uuid());
            Packets.send(p,Packets.remove(id));
        }
    }
    public void remove(PacketBundler packets) { PacketBundlerImpl.add(packets,Packets.remove(id)); }
}
