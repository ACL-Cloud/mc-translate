package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.UUID;
import java.util.stream.Stream;
import kr.toxicity.model.api.bukkit.entity.BaseBukkitEntity;
import kr.toxicity.model.api.bukkit.platform.BukkitAdapter;
import kr.toxicity.model.api.platform.*;
import net.kyori.adventure.text.Component;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataContainer;
import org.joml.Vector3f;

public class BaseEntityImpl implements BaseBukkitEntity {
    private final PlatformEntity platform;
    BaseEntityImpl(PlatformEntity platform) { this.platform=platform; }
    public PlatformEntity platform() { return platform; }
    public Object handle() { return entity(); }
    public UUID uuid() { return platform.uuid(); }
    public int id() { return entity().getEntityId(); }
    public PersistentDataContainer getPersistentDataContainer() { return entity().getPersistentDataContainer(); }
    public Component customName() {
        var name = entity().customName();
        return name==null && entity() instanceof Player p ? p.name() : name;
    }
    public boolean dead() { return entity().isDead(); }
    public boolean ground() { return entity().isOnGround(); }
    public boolean invisible() { return entity() instanceof LivingEntity e && e.isInvisible(); }
    public boolean glow() { return entity().isGlowing(); }
    public boolean onWalk() { return ground() && entity().getVelocity().setY(0).lengthSquared()>1e-5; }
    public boolean fly() { return entity() instanceof Player p ? p.isFlying() || p.isGliding() : !ground(); }
    public double scale() {
        var attr = entity() instanceof LivingEntity e ? e.getAttribute(Attribute.SCALE) : null;
        return attr==null ? 1 : attr.getValue();
    }
    public float pitch() { return entity().getLocation().getPitch(); }
    public float yaw() { return entity().getLocation().getYaw(); }
    public float headYaw() { return yaw(); }
    public float bodyYaw() { return yaw(); }
    public float damageTick() { return entity() instanceof LivingEntity e ? e.getNoDamageTicks() : 0; }
    public float walkSpeed() { return (float)entity().getVelocity().setY(0).length(); }
    public Vector3f passengerPosition(Vector3f out) { return out.set(0,(float)entity().getHeight()*.75f,0); }
    public Stream<PlatformPlayer> trackedBy() {
        var e = entity();
        double range = e.getWorld().getViewDistance()*16.0;
        return e.getWorld().getPlayers().stream().filter(p -> p.getLocation().distanceSquared(e.getLocation())<=range*range)
            .map(BukkitAdapter::adapt);
    }
}
