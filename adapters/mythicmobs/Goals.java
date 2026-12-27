package io.lumine.mythic.core.volatilecode.v26_3;

import com.destroystokyo.paper.entity.ai.*;
import io.lumine.mythic.api.adapters.*;
import io.lumine.mythic.api.volatilecode.VolatileCodeHandler;
import io.lumine.mythic.api.volatilecode.handlers.VolatileAIHandler;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.scheduler.BukkitTask;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class Goals implements VolatileAIHandler {
    private static final AtomicBoolean warned=new AtomicBoolean();
    private final Set<Mob> active=ConcurrentHashMap.newKeySet();
    private BukkitTask task;

    private static void unsupported(String goal) {
        if (warned.compareAndSet(false,true)) Bukkit.getLogger().warning("MythicMobs: unsupported AI goals are ignored, starting with "+goal);
    }
    public void navigateToLocation(AbstractEntity e,AbstractLocation l,double speed) {
        if (adapt(e) instanceof Mob m) m.getPathfinder().moveTo(adapt(l),speed);
    }
    public void clearPath(AbstractEntity e) { if (adapt(e) instanceof Mob m) m.getPathfinder().stopPathfinding(); }
    public void resetAI(AbstractEntity e) {
        if (adapt(e) instanceof Mob m) {
            clear(m,true);
            clear(m,false);
            m.setAI(true);
        }
    }
    public void addPathfinderGoals(LivingEntity e,List<String> goals) { apply(e,goals,false); }
    public void addTargetGoals(LivingEntity e,List<String> goals) { apply(e,goals,true); }

    private record Rule(GoalKey<Mob> getKey,GoalType type,Consumer<Mob> action) implements Goal<Mob> {
        public boolean shouldActivate() { return true; }
        public EnumSet<GoalType> getTypes() { return EnumSet.of(type); }
    }
    private void clear(Mob m,boolean targets) {
        var registry=Bukkit.getMobGoals();
        for (var goal : registry.getAllGoals(m))
            if (goal instanceof Rule r && (r.type==GoalType.TARGET)==targets) registry.removeGoal(m,r);
        if (targets) m.setTarget(null);
        else m.getPathfinder().stopPathfinding();
    }
    private synchronized void install(Mob m,String name,int priority,GoalType type,Consumer<Mob> action) {
        var key=GoalKey.of(Mob.class,new NamespacedKey("mythicmobs",name));
        var registry=Bukkit.getMobGoals();
        registry.removeGoal(m,key);
        registry.addGoal(m,priority,new Rule(key,type,action));
        active.add(m);
        // The native host stores Paper goals but leaves the vanilla AI loop to Pumpkin.
        if (task==null) task=Bukkit.getScheduler().runTaskTimer(VolatileCodeHandler.getPlugin(),this::refresh,1,10);
    }
    private synchronized void refresh() {
        for (var m : active) {
            var goals=Bukkit.getMobGoals().getAllGoals(m);
            if (Bukkit.getEntity(m.getUniqueId())!=m || m.isDead() || goals.stream().noneMatch(Rule.class::isInstance)) {
                active.remove(m);
                continue;
            }
            if (!m.hasAI()) continue;
            for (var goal : goals) if (goal instanceof Rule r) r.action.accept(m);
        }
        if (active.isEmpty()) { task.cancel(); task=null; }
    }
    private static void nearestPlayer(Mob m) {
        var current=m.getTarget();
        if (current!=null && current.isValid() && !current.isDead()) return;
        Player nearest=null;
        double distance=32*32;
        var pos=m.getLocation();
        for (Player p : m.getWorld().getPlayers()) {
            if (p.isDead() || p.getGameMode()==GameMode.SPECTATOR || p.getGameMode()==GameMode.CREATIVE) continue;
            double d=p.getLocation().distanceSquared(pos);
            if (d<distance) { nearest=p; distance=d; }
        }
        if (nearest!=null) m.setTarget(nearest);
    }
    private void apply(LivingEntity e,List<String> lines,boolean targets) {
        if (!(e instanceof Mob m)) return;
        int order=0;
        for (String line : lines) {
            String[] parts=line.trim().toLowerCase(Locale.ROOT).split("\\s+",2);
            int priority=++order;
            boolean numbered=parts.length==2 && parts[0].matches("[0-9]{1,9}");
            if (numbered) priority=Integer.parseInt(parts[0]);
            String goal=parts[numbered?1:0].split("[ {]",2)[0];
            switch (goal) {
                case "clear","removeall" -> clear(m,targets);
                case "players","player","nearestplayer","nearestattackableplayer" ->
                    install(m,goal,priority,GoalType.TARGET,Goals::nearestPlayer);
                case "meleeattack","melee","movetowardstarget","rangedattack","bowattack" -> {
                    m.setAI(true);
                    install(m,goal,priority,GoalType.MOVE,mob -> {
                        var target=mob.getTarget();
                        if (target!=null && target.isValid() && !mob.getPathfinder().hasPath()) mob.getPathfinder().moveTo(target,1);
                    });
                }
                case "lookattarget","lookatplayer" -> install(m,goal,priority,GoalType.LOOK,mob -> {
                    if (mob.getTarget()!=null) mob.lookAt(mob.getTarget());
                });
                case "hurtbytarget","hurtbyattacker" -> install(m,goal,priority,GoalType.TARGET,mob -> {
                    if (mob.getLastDamageCause() instanceof EntityDamageByEntityEvent hit &&
                            hit.getDamager() instanceof LivingEntity attacker && attacker.isValid()) mob.setTarget(attacker);
                });
                case "float","swim" -> m.getPathfinder().setCanFloat(true);
                case "opendoors" -> m.getPathfinder().setCanOpenDoors(true);
                default -> unsupported(goal);
            }
        }
    }
    public void setPathfindingMalus(AbstractEntity e,String name,float value) { unsupported(name); }
    public void setNavigationController(AbstractEntity e,String name) {
        if (name!=null && !Set.of("default","vanilla","none","").contains(name.toLowerCase(Locale.ROOT))) unsupported(name);
    }
}
