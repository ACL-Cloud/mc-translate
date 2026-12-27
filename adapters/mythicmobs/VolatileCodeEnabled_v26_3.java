package io.lumine.mythic.core.volatilecode;

import io.lumine.mythic.api.adapters.*;
import io.lumine.mythic.api.skills.SkillCaster;
import io.lumine.mythic.api.volatilecode.VolatileCodeHandler;
import io.lumine.mythic.api.volatilecode.handlers.*;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.core.mobs.ActiveMob;
import io.lumine.mythic.core.utils.jnbt.CompoundTag;
import io.lumine.mythic.core.utils.jnbt.Tag;
import io.lumine.mythic.core.volatilecode.v26_3.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class VolatileCodeEnabled_v26_3 implements VolatileCodeHandler {
    private final Actors actors=new Actors();
    private final Terrain terrain=new Terrain();
    private final Gear gear=new Gear();
    private final Goals goals=new Goals();
    private final Effects effects=new Effects();
    public VolatileAIHandler getAIHandler() { return goals; }
    public VolatileBlockHandler getBlockHandler() { return terrain; }
    public VolatileCompatibilityHandler getCompatibilityHandler() { return terrain; }
    public VolatileEntityHandler getEntityHandler() { return actors; }
    public VolatileItemHandler getItemHandler() { return gear; }
    public VolatilePacketHandler getPacketHandler() { return effects; }
    public VolatileParticleHandler getParticleHandler() { return effects; }
    public VolatileSpawningHandler getSpawningHandler() { return terrain; }
    public VolatileWorldHandler getWorldHandler() { return terrain; }
    public CompoundTag createCompoundTag(Map<String,Tag> tags) { return new VolatileCompoundTag(tags); }
    public boolean doDamage(ActiveMob mob,AbstractEntity target,float amount) { return actors.hit(mob,target,amount); }
    public double getAbsorptionHearts(LivingEntity e) { return e.getAbsorptionAmount(); }
    public float getItemRecharge(Player player) { return gear.getItemRecharge(player); }
    public boolean getItemRecharging(Player player) { return gear.getItemRecharging(player); }
    public void doEffectArmSwing(AbstractEntity e) { if (adapt(e) instanceof LivingEntity living) living.swingMainHand(); }
    public void lookAt(AbstractEntity e,float yaw,float pitch) { actors.setEntityRotation(e,pitch,yaw); }
    public void setHeadYaw(AbstractEntity e,float yaw) { lookAt(e,yaw,adapt(e).getLocation().getPitch()); }
    public void lookAtLocation(AbstractEntity e,AbstractLocation dest,boolean headOnly,boolean immediate) {
        var from=adapt(e).getLocation();
        from.setDirection(adapt(dest).toVector().subtract(from.toVector()));
        if (headOnly) actors.head(adapt(e),from.getYaw());
        else lookAt(e,from.getYaw(),from.getPitch());
    }
    public void lookAtEntity(AbstractEntity e,AbstractEntity target,boolean headOnly,boolean immediate) {
        lookAtLocation(e,target.getLocation(),headOnly,immediate);
    }
    public void sendResourcePack(AbstractPlayer p,String url,String hash) {
        if (hash!=null && hash.matches("[a-fA-F0-9]{40}")) adapt(p).setResourcePack(url,HexFormat.of().parseHex(hash));
        else adapt(p).setResourcePack(url);
    }
    public void applyPhysics(Block b) { terrain.applyPhysics(b); }
    public void setChickenHostile(Chicken c) { goals.addTargetGoals(c,List.of("players")); }
    public Set<AbstractEntity> getEntitiesBySelector(SkillCaster caster,String selector) {
        Set<AbstractEntity> found=new LinkedHashSet<>();
        if ("@s".equals(selector)) found.add(caster.getEntity());
        else for (Entity e : Bukkit.selectEntities(adapt(caster.getEntity()),selector)) found.add(BukkitAdapter.adapt(e));
        return found;
    }
    public void saveSkinData(Player player,String name) { gear.remember(player,name); }
    public void CreateFireworksExplosion(Location l,boolean flicker,boolean trail,int type,int[] colors,int[] fades,int duration) {
        var types=FireworkEffect.Type.values();
        var effect=FireworkEffect.builder().flicker(flicker).trail(trail).with(types[Math.clamp(type,0,types.length-1)]);
        if (colors==null || colors.length==0) effect.withColor(Color.WHITE);
        else for (int c : colors) effect.withColor(Color.fromRGB(c&0xffffff));
        if (fades!=null) for (int c : fades) effect.withFade(Color.fromRGB(c&0xffffff));
        var rocket=l.getWorld().spawn(l,Firework.class);
        var meta=rocket.getFireworkMeta();
        meta.addEffect(effect.build());
        meta.setPower(Math.clamp(duration,0,127));
        rocket.setFireworkMeta(meta);
        if (duration==0) rocket.detonate();
    }
}
