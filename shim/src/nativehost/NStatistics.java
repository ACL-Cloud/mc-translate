package nativehost;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.EntityType;
import org.mockbukkit.mockbukkit.statistic.StatisticsMock;

/** What the server counts for a connected player. */
final class NStatistics extends StatisticsMock {
    private static final List<String> CUSTOM = List.of(("leave_game play_one_minute total_world_time time_since_death time_since_rest sneak_time walk_one_cm crouch_one_cm sprint_one_cm "
        + "walk_on_water_one_cm fall_one_cm climb_one_cm fly_one_cm walk_under_water_one_cm minecart_one_cm boat_one_cm pig_one_cm happy_ghast_one_cm horse_one_cm aviate_one_cm swim_one_cm "
        + "strider_one_cm nautilus_one_cm jump drop_count damage_dealt damage_dealt_absorbed damage_dealt_resisted damage_taken damage_blocked_by_shield damage_absorbed damage_resisted deaths "
        + "mob_kills animals_bred player_kills fish_caught talked_to_villager traded_with_villager cake_slices_eaten cauldron_filled cauldron_used armor_cleaned banner_cleaned clean_shulker_box "
        + "brewingstand_interaction beacon_interaction dropper_inspected hopper_inspected dispenser_inspected noteblock_played noteblock_tuned flower_potted trapped_chest_triggered enderchest_opened "
        + "item_enchanted record_played furnace_interaction crafting_table_interaction chest_opened sleep_in_bed sleep_in_straw_bed shulker_box_opened open_barrel interact_with_blast_furnace "
        + "interact_with_smoker interact_with_lectern interact_with_campfire interact_with_cartography_table interact_with_loom interact_with_stonecutter bell_ring raid_trigger raid_win "
        + "interact_with_anvil interact_with_grindstone target_hit interact_with_smithing_table").split(" "));
    private static Map<Material, Integer> items, blocks;
    private final String player;

    NStatistics(String player) { this.player = player; }

    private static String category(Statistic s) {
        return switch (s) {
            case DROP -> "dropped"; case PICKUP -> "picked-up"; case MINE_BLOCK -> "mined"; case USE_ITEM -> "used"; case BREAK_ITEM -> "broken"; case CRAFT_ITEM -> "crafted";
            case KILL_ENTITY -> "killed"; case ENTITY_KILLED_BY -> "killed-by"; default -> "custom";
        };
    }
    private static int custom(Statistic s) { return CUSTOM.indexOf(s.name().toLowerCase(Locale.ROOT)); }

    /** Number of an item or a block in the registry: Bukkit lists both in that order. */
    static synchronized int number(Material m, boolean block) {
        if (items == null) {
            items = new HashMap<>(); blocks = new HashMap<>();
            for (Material x : Material.values()) if (!x.isLegacy() && x.isItem()) items.put(x, items.size());
            for (var d : Blocks.sorted()) { Material x = Material.matchMaterial(d.name); if (x != null) blocks.put(x, blocks.size()); }
        }
        return (block ? blocks : items).getOrDefault(m, -1);
    }

    private int get(Statistic s, int id) { return id < 0 ? 0 : Convert.i(Host.call("p.stat", player, category(s), id)); }
    private void put(Statistic s, int id, int value) {
        if (value < 0) throw new IllegalArgumentException("Value must be greater than or equal to 0");
        if (id >= 0) Host.call("p.setstat", player, category(s), id, value);
    }
    private static void is(boolean ok, String what) { if (!ok) throw new IllegalArgumentException(what); }
    private static int of(Statistic s, Material m) {
        is(s.getType() == Statistic.Type.ITEM || s.getType() == Statistic.Type.BLOCK, "This statistic does not take a Material parameter");
        return number(m, s.getType() == Statistic.Type.BLOCK);
    }

    @Override public int getStatistic(Statistic s) { is(s.getType() == Statistic.Type.UNTYPED, "Must supply additional parameter for this statistic"); return get(s, custom(s)); }
    @Override public void setStatistic(Statistic s, int v) { is(s.getType() == Statistic.Type.UNTYPED, "Must supply additional parameter for this statistic"); put(s, custom(s), v); }
    @Override public int getStatistic(Statistic s, Material m) { return get(s, of(s, m)); }
    @Override public void setStatistic(Statistic s, Material m, int v) { put(s, of(s, m), v); }
    // The bridge finds the number of an entity type from its name.
    @Override public int getStatistic(Statistic s, EntityType t) { return Convert.i(Host.call("p.stat", player, category(s), t.getKey().getKey())); }
    @Override public void setStatistic(Statistic s, EntityType t, int v) { is(v >= 0, "Value must be greater than or equal to 0"); Host.call("p.setstat", player, category(s), t.getKey().getKey(), v); }
}
