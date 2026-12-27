package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.api.adapters.*;
import io.lumine.mythic.api.skills.SkillCaster;
import io.lumine.mythic.api.skills.damage.DamageMetadata;
import io.lumine.mythic.api.volatilecode.VolatileCodeHandler;
import io.lumine.mythic.api.volatilecode.handlers.VolatileEntityHandler;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.adapters.attributes.BukkitAttributable;
import io.lumine.mythic.core.glow.GlowColor;
import io.lumine.mythic.core.mobs.ActiveMob;
import io.lumine.mythic.core.utils.jnbt.CompoundTag;
import io.lumine.mythic.core.utils.jnbt.Tag;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.world.level.storage.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class Actors implements VolatileEntityHandler {
    public boolean hasDefaultAttributes(EntityType type) { return getDefaultAttributes(type)!=null; }
    public BukkitAttributable getDefaultAttributes(EntityType type) { return Defaults.forType(type); }
    public void registerAttribute(AbstractEntity target,Attribute a) {
        if (adapt(target) instanceof LivingEntity e && e.getAttribute(a)==null) e.registerAttribute(a);
    }
    private net.minecraft.world.entity.Entity handle(AbstractEntity e) { return new net.minecraft.world.entity.Entity(adapt(e)) {}; }
    private net.minecraft.nbt.CompoundTag read(AbstractEntity e) {
        var data=new net.minecraft.nbt.CompoundTag();
        handle(e).saveWithoutId(new TagValueOutput(data));
        return data;
    }
    public CompoundTag getNBTData(AbstractEntity e) { return VolatileCompoundTag.fromNMSTag(read(e)); }
    public AbstractEntity addNBTData(AbstractEntity e,String key,Tag value) {
        return setNBTData(e,new VolatileCompoundTag(Map.of(key,value)));
    }
    public AbstractEntity setNBTData(AbstractEntity e,CompoundTag tags) {
        var base=read(e);
        base.raw().putAll(VolatileCompoundTag.raw(tags,null));
        handle(e).load(new TagValueInput(base));
        return e;
    }
    public boolean hit(SkillCaster source,AbstractEntity victim,double amount) {
        if (victim==null || !(adapt(victim) instanceof Damageable d) || d.isDead() || !(amount>0) || !Double.isFinite(amount)) return false;
        if (source instanceof ActiveMob active) active.setLastDamageSkillAmount(amount);
        if (d instanceof Player || source==null || source.getEntity()==null) d.damage(amount);
        else d.damage(amount,adapt(source.getEntity()));
        return true;
    }
    public boolean doDamage(DamageMetadata data,AbstractEntity target) {
        if (target==null || !target.isDamageable()) return false;
        var source=data.getDamager();
        var attacker=source==null?null:source.getEntity();
        var before=Boolean.TRUE.equals(data.getPreventsKnockback())?target.getVelocity():null;
        boolean busy=source!=null && source.isUsingDamageSkill();
        try {
            if (source!=null) source.setUsingDamageSkill(true);
            if (attacker!=null) attacker.setMetadata("doing-skill-damage",true);
            target.setMetadata("skill-damage",data);
            return hit(source,target,data.getAmount());
        } finally {
            if (source!=null) source.setUsingDamageSkill(busy);
            if (attacker!=null) attacker.removeMetadata("doing-skill-damage");
            target.removeMetadata("skill-damage");
            if (Boolean.TRUE.equals(data.getPreventsImmunity())) target.setNoDamageTicks(0);
            if (before!=null && !target.isDead()) target.setVelocity(before);
        }
    }
    public boolean isEntityInMotion(AbstractEntity e,boolean exact) { return adapt(e).getVelocity().lengthSquared()>(exact?0:1e-5); }
    public AbstractVector getEntityMotion(AbstractEntity e) { return adapt(adapt(e).getVelocity()); }
    public void setLocation(AbstractEntity e,AbstractLocation pos) { adapt(e).teleport(adapt(pos)); }
    public void setLocation(AbstractEntity e,double x,double y,double z,float yaw,float pitch) {
        setLocation(e,x,y,z,yaw,pitch,false,false);
    }
    public void setLocation(AbstractEntity e,double x,double y,double z,float yaw,float pitch,boolean noRotation,boolean noGravity) {
        Entity entity=adapt(e);
        var l=entity.getLocation();
        l.set(x,y,z);
        if (!noRotation) { l.setYaw(yaw); l.setPitch(pitch); }
        entity.teleport(l);
        if (noGravity) entity.setGravity(false);
    }
    public void setItemPosition(AbstractEntity e,AbstractLocation l) { setLocation(e,l); }
    public void setPlayerRotation(AbstractPlayer p,float yaw,float pitch,boolean relative) {
        var l=adapt(p).getLocation();
        l.setYaw(yaw+(relative?l.getYaw():0));
        l.setPitch(pitch+(relative?l.getPitch():0));
        adapt(p).teleport(l);
    }
    public void setEntityRotation(AbstractEntity e,float pitch,float yaw) {
        if (e instanceof AbstractPlayer p) setPlayerRotation(p,yaw,pitch,false);
        else adapt(e).setRotation(yaw,pitch);
        head(adapt(e),yaw);
    }
    public void setEntityPitch(AbstractEntity e,float pitch) { setEntityRotation(e,pitch,adapt(e).getLocation().getYaw()); }
    public void head(Entity e,float yaw) { broadcast(e,Packets.head(e.getEntityId(),yaw)); }
    private void broadcast(Entity e,byte[] packet) { e.getTrackedBy().forEach(p -> Packets.send(p,packet)); }
    public void sendEntityTeleportPacket(AbstractEntity target) {
        var e=adapt(target);
        var l=e.getLocation();
        broadcast(e,Packets.sync(e.getEntityId(),l,l.getYaw(),e.isOnGround()));
    }
    public int getNextEntityId() { return Packets.nextId(); }
    public Collection<AbstractPlayer> getTrackedPlayers(AbstractEntity e) { return adapt(e).getTrackedBy().stream().map(BukkitAdapter::adapt).toList(); }
    public void setArmorStandNoGravity(AbstractEntity e) { adapt(e).setGravity(false); }
    public float getEntityAbsorptionHearts(AbstractEntity e) { return adapt(e) instanceof Damageable d ? (float)d.getAbsorptionAmount() : 0; }
    public void setEntityAbsorptionHearts(AbstractEntity e,float amount) { if (adapt(e) instanceof Damageable d) d.setAbsorptionAmount(Math.max(0,amount)); }
    public void setEntitySpawnReason(AbstractEntity e,SpawnReason reason) { if (adapt(e) instanceof EntityMock m) m.setSpawnReason(reason); }
    public void setHitBox(AbstractEntity target,double width,double height) {
        if (!(adapt(target) instanceof Interaction i) || !(width>=0 && width<=Float.MAX_VALUE && height>=0 && height<=Float.MAX_VALUE)) return;
        i.setInteractionWidth((float)width);
        i.setInteractionHeight((float)height);
        broadcast(i,new Packets.Meta(i.getEntityId()).decimal(8,(float)width).decimal(9,(float)height).build());
    }
    public boolean shootFrogTongue(AbstractEntity source,AbstractEntity target) {
        if (!(adapt(source) instanceof Frog frog) || target==null) return false;
        Entity prey=adapt(target);
        if (prey==null || prey.getWorld()!=frog.getWorld() || frog.getTongueTarget()!=null) return false;
        frog.setTongueTarget(prey);
        int id=frog.getEntityId();
        broadcast(frog,new Packets.Meta(id).pose(6,Pose.USING_TONGUE.ordinal()).number(19,19,prey.getEntityId()+1).build());
        Bukkit.getScheduler().runTaskLater(VolatileCodeHandler.getPlugin(),() -> {
            if (frog.getTongueTarget()!=prey) return;
            frog.setTongueTarget(null);
            if (frog.isValid()) broadcast(frog,new Packets.Meta(id).pose(6,frog.getPose().ordinal()).number(19,19,0).build());
        },10);
        return true;
    }
    public void setEntityPose(AbstractEntity target,String id) {
        if (id==null) return;
        if ("crouching".equalsIgnoreCase(id)) id="sneaking";
        try {
            var pose=Pose.valueOf(id.toUpperCase(Locale.ROOT));
            var e=adapt(target);
            e.setPose(pose,true);
            broadcast(e,new Packets.Meta(e.getEntityId()).pose(6,pose.ordinal()).build());
        } catch (IllegalArgumentException ignored) {}
    }
    public double getPassengerRidingOffset(AbstractEntity e) { return adapt(e).getHeight()*.75; }
    public float getPassengerRidingOffset(AbstractEntity e,AbstractEntity passenger) { return (float)getPassengerRidingOffset(e); }
    public void setCustomName(AbstractEntity e,String name) {
        adapt(e).customName(name==null?null:LegacyComponentSerializer.legacySection().deserialize(name));
    }
    public void spawnFakeLightning(AbstractLocation l,double radius) {
        var pos=adapt(l);
        int id=Packets.nextId();
        var bolt=Packets.add(id,UUID.randomUUID(),EntityType.LIGHTNING_BOLT,pos,0,0,null);
        var viewers=pos.getWorld().getPlayers().stream().filter(p -> radius<=0 || p.getLocation().distanceSquared(pos)<=radius*radius).toList();
        viewers.forEach(p -> Packets.send(p,bolt));
        Bukkit.getScheduler().runTaskLater(VolatileCodeHandler.getPlugin(),() -> viewers.forEach(p -> Packets.send(p,Packets.remove(id))),3);
    }
    public void sendGameStateChange(AbstractPlayer p,int event,int value) { Packets.send(adapt(p),Packets.gameEvent(event,value)); }
    public void forcePlayCredits(AbstractPlayer p,float value) { Packets.send(adapt(p),Packets.gameEvent(4,value)); }
    public void forceCloseWindow(AbstractPlayer p) { adapt(p).closeInventory(); }
    public void sendActionBarMessageToPlayer(AbstractPlayer p,String msg) { adapt(p).sendActionBar(msg); }
    public void sendPlayerFakeInventoryItem(AbstractPlayer p,ItemStack item,int slot) { Packets.send(adapt(p),Packets.slot(0,0,slot<9?36+slot:slot,item)); }
    public void playTotemEffect(AbstractPlayer p,ItemStack item) {
        var player=adapt(p);
        Packets.bundle(player,List.of(Packets.slot(0,0,45,item),Packets.event(player.getEntityId(),35)));
        Bukkit.getScheduler().runTaskLater(VolatileCodeHandler.getPlugin(),() -> {
            if (player.isOnline()) sendPlayerFakeInventoryItem(p,player.getInventory().getItemInOffHand(),45);
        },1);
    }
    public void playTotemEffect(AbstractPlayer p,int model) {
        var item=new ItemStack(Material.TOTEM_OF_UNDYING);
        item.editMeta(m -> m.setCustomModelData(model));
        playTotemEffect(p,item);
    }
    public void playFreezeEffect(AbstractPlayer p,int ticks) {
        var player=adapt(p);
        Packets.send(player,new Packets.Meta(player.getEntityId()).integer(7,ticks).build());
    }
    public void playEntityAnimation(AbstractEntity e,byte effect,Collection<AbstractPlayer> players) {
        int id=adapt(e).getEntityId();
        byte[] raw=switch(effect) {
            case 0,3 -> Packets.swing(id,effect==3);
            case 2 -> Packets.animate(id,0);
            case 4,5 -> Packets.animate(id,effect-3);
            default -> Packets.event(id,effect);
        };
        players.forEach(p -> Packets.send(adapt(p),raw));
    }
    public void setPlayerTickRate(AbstractPlayer p,float rate,boolean frozen) { Packets.send(adapt(p),MythicWire.ticking(rate,frozen)); }
    public void resetPlayerTickRate(AbstractPlayer p) { setPlayerTickRate(p,20,false); }
    public void setPlayerWorldBorder(AbstractPlayer p,AbstractLocation center,int radius) {
        if (radius<=0) { adapt(p).setWorldBorder(null); return; }
        var border=Bukkit.createWorldBorder();
        border.setCenter(center.getX(),center.getZ());
        border.setSize(radius*2d);
        adapt(p).setWorldBorder(border);
    }
    public void stopUsingItem(AbstractEntity e) { if (adapt(e) instanceof LivingEntity living) living.clearActiveItem(); }
    public boolean isUsingSpyglass(AbstractPlayer p) { return adapt(p).hasActiveItem() && adapt(p).getActiveItem().getType()==Material.SPYGLASS; }
    public boolean canBeHitByProjectile(AbstractEntity target) {
        var e=adapt(target);
        return e.isValid() && !e.isDead() && !(e instanceof Player p && p.getGameMode()==GameMode.SPECTATOR);
    }
    public void setGlowing(AbstractEntity target,boolean glow,AbstractPlayer viewer) {
        var e=adapt(target);
        int flags=(e.getFireTicks()>0?1:0)|(e instanceof Player p && p.isSneaking()?2:0)
            |(e instanceof LivingEntity l && l.isInvisible()?32:0)|(glow?64:0);
        Packets.send(adapt(viewer),new Packets.Meta(e.getEntityId()).bits(0,flags).build());
    }
    public void initTeams(AbstractPlayer p) {
        for (var color : GlowColor.values()) {
            var empty=Component.empty();
            var team=new Packets.Team(Component.text(color.name()),empty,empty,0,0,ChatColor.valueOf(color.name()).ordinal(),0);
            Packets.send(adapt(p),Packets.team(color.teamName(),0,team,List.of()));
        }
    }
    public void setGlowColor(AbstractEntity target,GlowColor color,AbstractPlayer viewer) {
        var e=adapt(target);
        Packets.send(adapt(viewer),Packets.team(color.teamName(),3,null,List.of(e instanceof Player ? e.getName() : e.getUniqueId().toString())));
    }
    private final Map<UUID,Map<String,Integer>> durations=new ConcurrentHashMap<>();
    public void setItemGroupCooldown(AbstractPlayer p,String key,int ticks) {
        var player=adapt(p);
        player.setCooldown(NamespacedKey.fromString(key),ticks);
        var map=durations.computeIfAbsent(player.getUniqueId(),id -> new ConcurrentHashMap<>());
        if (ticks>0) map.put(key,ticks); else map.remove(key);
    }
    public void removeItemGroupCooldown(AbstractPlayer p,String key) { setItemGroupCooldown(p,key,0); }
    public float getItemGroupCooldownPercent(AbstractPlayer p,String key) {
        var player=adapt(p);
        int left=player.getCooldown(NamespacedKey.fromString(key));
        int duration=durations.getOrDefault(player.getUniqueId(),Map.of()).getOrDefault(key,Math.max(1,left));
        return (float)left/duration;
    }
}
