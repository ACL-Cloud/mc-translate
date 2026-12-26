package nativehost;

import com.destroystokyo.paper.entity.Pathfinder;
import org.bukkit.Location;
import org.bukkit.entity.*;

record NPathfinder(Mob mob, NEntityLink link) implements Pathfinder {
    public Mob getEntity() { return mob; }
    public boolean hasPath() { return link.call("navigating"); }
    public void stopPathfinding() { link.request("stop"); }
    public boolean moveTo(Location l,double speed) {
        return l.getWorld()==mob.getWorld() && link.<Boolean>call("navigate",l.getX(),l.getY(),l.getZ(),speed);
    }
    public boolean moveTo(Entity target,double speed) { return link.call("follow",target,speed); }
    public boolean moveTo(LivingEntity target,double speed) { return moveTo((Entity)target,speed); }
    public boolean moveTo(PathResult path,double speed) { return path!=null && moveTo(path.getFinalPoint(),speed); }
    public PathResult getCurrentPath() { return null; }
    public PathResult findPath(Location target,int range) { return null; }
    public PathResult findPath(Entity target,int range) { return null; }
    public boolean canOpenDoors() { return false; }
    public boolean canPassDoors() { return true; }
    public boolean canFloat() { return false; }
    public void setCanOpenDoors(boolean value) {}
    public void setCanPassDoors(boolean value) {}
    public void setCanFloat(boolean value) {}
}
