package org.bukkit.craftbukkit.scoreboard;

import java.util.*;
import org.bukkit.scoreboard.Criteria;

/** Name plugins look for by reflection: the simple criteria. Our own class: nothing comes from the original server. */
public final class CraftCriteria {
    static final Map<String, Criteria> DEFAULTS;
    static {
        Map<String, Criteria> all = new LinkedHashMap<>();
        for (Criteria c : new Criteria[] { Criteria.DUMMY, Criteria.TRIGGER, Criteria.DEATH_COUNT, Criteria.PLAYER_KILL_COUNT, Criteria.TOTAL_KILL_COUNT, Criteria.HEALTH, Criteria.FOOD, Criteria.AIR, Criteria.ARMOR, Criteria.XP, Criteria.LEVEL }) all.put(c.getName(), c);
        DEFAULTS = Collections.unmodifiableMap(all);
    }
    private CraftCriteria() {}
}
