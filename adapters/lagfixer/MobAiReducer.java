package xyz.lychee.lagfixer.nms.v26_3;

import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.world.EntitiesLoadEvent;
import xyz.lychee.lagfixer.modules.MobAiReducerModule;

public class MobAiReducer extends MobAiReducerModule.NMS {
    public MobAiReducer(MobAiReducerModule module) { super(module); }
    @Override public void load() {}
    @Override public void purge() {}
    @Override public void optimize(Entity e, boolean first) {
        if (!(e instanceof Creature c)) return;
        if (c.isCollidable() != getModule().isCollides()) c.setCollidable(getModule().isCollides());
        if (c.isSilent() != getModule().isSilent()) c.setSilent(getModule().isSilent());
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLoad(EntitiesLoadEvent e) {
        if (getModule().canContinue(e.getWorld())) for (Entity x : e.getEntities()) if (getModule().isEnabled(x)) optimize(x, false);
    }
}
