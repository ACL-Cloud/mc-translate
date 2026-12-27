package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.api.adapters.*;
import io.lumine.mythic.api.volatilecode.handlers.VolatileAIHandler;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.*;
import org.bukkit.entity.*;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class Goals implements VolatileAIHandler {
    private static final AtomicBoolean warned=new AtomicBoolean();
    private static void unsupported(String goal) {
        if (warned.compareAndSet(false,true)) Bukkit.getLogger().warning("MythicMobs: unsupported AI goals are ignored, starting with "+goal);
    }
    public void navigateToLocation(AbstractEntity e,AbstractLocation l,double speed) {
        if (adapt(e) instanceof Mob m) m.getPathfinder().moveTo(adapt(l),speed);
    }
    public void clearPath(AbstractEntity e) { if (adapt(e) instanceof Mob m) m.getPathfinder().stopPathfinding(); }
    public void resetAI(AbstractEntity e) {
        clearPath(e);
        if (adapt(e) instanceof Mob m) { m.setTarget(null); m.setAI(true); }
    }
    public void addPathfinderGoals(LivingEntity e,List<String> goals) { apply(e,goals,false); }
    public void addTargetGoals(LivingEntity e,List<String> goals) { apply(e,goals,true); }
    private void apply(LivingEntity e,List<String> goals,boolean targets) {
        if (!(e instanceof Mob m)) return;
        for (String line : goals) {
            String goal=line.trim().toLowerCase(Locale.ROOT).replaceFirst("^[0-9]+\\s+","").split("[ {]",2)[0];
            switch (goal) {
                case "clear","removeall" -> {
                    if (targets) m.setTarget(null);
                    else m.getPathfinder().stopPathfinding();
                }
                case "players","player","nearestplayer","nearestattackabletarget" -> {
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
                case "meleeattack","melee","movetowardstarget","rangedattack","bowattack" -> {
                    m.setAI(true);
                    var target=m.getTarget();
                    if (target!=null) m.getPathfinder().moveTo(target,1);
                }
                case "hurtbytarget","hurtbyattacker" -> { if (m.getKiller()!=null) m.setTarget(m.getKiller()); }
                case "float","swim" -> m.getPathfinder().setCanFloat(true);
                case "opendoors" -> m.getPathfinder().setCanOpenDoors(true);
                default -> unsupported(goal);
            }
        }
    }
    public void setPathfindingMalus(AbstractEntity e,String name,float value) { unsupported(name); }
    public void setNavigationController(AbstractEntity e,String name) { unsupported(name); }
}
