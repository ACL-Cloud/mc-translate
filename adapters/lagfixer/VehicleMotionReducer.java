package xyz.lychee.lagfixer.nms.v26_3;

import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Minecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.world.EntitiesLoadEvent;
import xyz.lychee.lagfixer.modules.VehicleMotionReducerModule;

public class VehicleMotionReducer extends VehicleMotionReducerModule.NMS {
    public VehicleMotionReducer(VehicleMotionReducerModule module) { super(module); }
    @Override public boolean optimize(Entity e) {
        if (e instanceof Boat && getModule().isBoat()) e.setSilent(getModule().isBoat_silent());
        else if (e instanceof Minecart && getModule().isMinecart()) e.setSilent(getModule().isMinecart_silent());
        else return false;
        return true;
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLoad(EntitiesLoadEvent e) { if (getModule().canContinue(e.getWorld())) e.getEntities().forEach(this::optimize); }
}
