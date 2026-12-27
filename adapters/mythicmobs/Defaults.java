package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.bukkit.adapters.attributes.*;
import java.util.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.EntityType;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;

final class Defaults {
    private static final Map<String,Map<String,Double>> VALUES=new HashMap<>();
    private static final class Base extends AttributeInstanceMock implements ImmutableAttributeInstance {
        Base(Attribute key,double value) { super(key,value); }
    }
    static BukkitAttributable forType(EntityType type) {
        var row=VALUES.get(type.getKey().getKey());
        if (row==null) return null;
        return key -> {
            var a=key.getBukkitAttribute();
            Double value=a==null ? null : row.get(a.getKey().getKey());
            return value==null ? null : new Base(a,value);
        };
    }

    // Shared values and per-species overrides from Pumpkin's 26.4.1 entity registry.
    static {
        var common=new HashMap<String,Double>();
        common.put("air_drag_modifier",1.0);
        common.put("armor",0.0);
        common.put("armor_toughness",0.0);
        common.put("attack_knockback",0.0);
        common.put("below_name_distance",10.0);
        common.put("bounciness",0.0);
        common.put("burning_time",1.0);
        common.put("camera_distance",4.0);
        common.put("entity_interaction_range",3.0);
        common.put("explosion_knockback_resistance",0.0);
        common.put("fall_damage_multiplier",1.0);
        common.put("friction_modifier",1.0);
        common.put("gravity",0.08);
        common.put("jump_strength",0.41999998688697815);
        common.put("knockback_resistance",0.0);
        common.put("max_absorption",0.0);
        common.put("max_health",20.0);
        common.put("movement_efficiency",0.0);
        common.put("movement_speed",0.7);
        common.put("name_tag_distance",64.0);
        common.put("oxygen_bonus",0.0);
        common.put("safe_fall_distance",3.0);
        common.put("scale",1.0);
        common.put("step_height",0.6);
        common.put("water_movement_efficiency",0.0);
        common.put("waypoint_transmit_range",0.0);
        for (String line : """
            allay attack_damage=2.0 flying_speed=0.10000000149011612 follow_range=16.0 movement_speed=0.10000000149011612
            armadillo follow_range=16.0 max_health=12.0 movement_speed=0.14 tempt_range=10.0
            armor_stand step_height=0.0
            axolotl attack_damage=2.0 follow_range=16.0 max_health=14.0 movement_speed=1.0 step_height=1.0 tempt_range=10.0
            bat follow_range=16.0 max_health=6.0
            bee attack_damage=2.0 flying_speed=0.6000000238418579 follow_range=16.0 max_health=10.0 movement_speed=0.30000001192092896 tempt_range=10.0
            blaze attack_damage=6.0 follow_range=48.0 movement_speed=0.23000000417232513
            bogged,parched attack_damage=2.0 follow_range=16.0 max_health=16.0 movement_speed=0.25
            breeze attack_damage=3.0 follow_range=24.0 max_health=30.0 movement_speed=0.6299999952316284
            camel,camel_husk fall_damage_multiplier=0.5 follow_range=16.0 max_health=32.0 movement_speed=0.09000000357627869 safe_fall_distance=6.0 step_height=1.5 tempt_range=10.0
            cat,ocelot attack_damage=3.0 follow_range=16.0 max_health=10.0 movement_speed=0.30000001192092896 tempt_range=10.0
            cave_spider attack_damage=2.0 follow_range=16.0 max_health=12.0 movement_speed=0.30000001192092896
            chicken follow_range=16.0 max_health=4.0 movement_speed=0.25 tempt_range=10.0
            cod,pufferfish,salmon,tropical_fish follow_range=16.0 max_health=3.0
            copper_golem follow_range=16.0 max_health=12.0 movement_speed=0.20000000298023224 step_height=1.0
            cow,mooshroom follow_range=16.0 max_health=10.0 movement_speed=0.20000000298023224 tempt_range=10.0
            creaking attack_damage=3.0 follow_range=32.0 max_health=1.0 movement_speed=0.4000000059604645 step_height=1.0625
            creeper,skeleton,stray,wither_skeleton attack_damage=2.0 follow_range=16.0 movement_speed=0.25
            dolphin attack_damage=3.0 follow_range=16.0 max_health=10.0 movement_speed=1.2000000476837158
            donkey,llama,mule,trader_llama fall_damage_multiplier=0.5 follow_range=16.0 jump_strength=0.5 max_health=53.0 movement_speed=0.17499999701976776 safe_fall_distance=6.0 step_height=1.0 tempt_range=10.0
            drowned armor=2.0 attack_damage=3.0 follow_range=35.0 movement_speed=0.23000000417232513 spawn_reinforcements=0.0 step_height=1.0
            elder_guardian attack_damage=8.0 follow_range=16.0 max_health=80.0 movement_speed=0.30000001192092896
            enderman attack_damage=7.0 follow_range=64.0 max_health=40.0 movement_speed=0.30000001192092896 step_height=1.0
            endermite attack_damage=2.0 follow_range=16.0 max_health=8.0 movement_speed=0.25
            ender_dragon camera_distance=16.0 follow_range=16.0 max_health=200.0
            evoker attack_damage=2.0 follow_range=12.0 max_health=24.0 movement_speed=0.5
            fox attack_damage=2.0 follow_range=32.0 max_health=10.0 movement_speed=0.30000001192092896 safe_fall_distance=5.0 tempt_range=10.0
            frog attack_damage=10.0 follow_range=16.0 max_health=10.0 movement_speed=1.0 step_height=1.0 tempt_range=10.0
            frostbite armor=2.0 attack_damage=3.0 follow_range=35.0 max_health=24.0 movement_speed=0.20999999344348907 spawn_reinforcements=0.0
            ghast camera_distance=8.0 flying_speed=0.06 follow_range=100.0 max_health=10.0
            happy_ghast camera_distance=8.0 flying_speed=0.05 follow_range=16.0 movement_speed=0.05 tempt_range=16.0
            giant attack_damage=50.0 camera_distance=16.0 follow_range=16.0 max_health=100.0 movement_speed=0.5
            glow_squid,squid follow_range=16.0 max_health=10.0
            goat attack_damage=2.0 follow_range=16.0 max_health=10.0 movement_speed=0.20000000298023224 tempt_range=10.0
            guardian attack_damage=6.0 follow_range=16.0 max_health=30.0 movement_speed=0.5
            hoglin,zoglin attack_damage=6.0 attack_knockback=1.0 follow_range=16.0 knockback_resistance=0.6000000238418579 max_health=40.0 movement_speed=0.30000001192092896
            horse fall_damage_multiplier=0.5 follow_range=16.0 jump_strength=0.7 max_health=53.0 movement_speed=0.22499999403953552 safe_fall_distance=6.0 step_height=1.0 tempt_range=10.0
            husk,zombie,zombie_villager armor=2.0 attack_damage=3.0 follow_range=35.0 movement_speed=0.23000000417232513 spawn_reinforcements=0.0
            illusioner attack_damage=2.0 follow_range=18.0 max_health=32.0 movement_speed=0.5
            iron_golem attack_damage=15.0 follow_range=16.0 knockback_resistance=1.0 max_health=100.0 movement_speed=0.25 step_height=1.0
            magma_cube attack_damage=2.0 follow_range=16.0 movement_speed=0.20000000298023224
            mannequin
            nautilus attack_damage=3.0 follow_range=16.0 knockback_resistance=0.30000001192092896 max_health=15.0 movement_speed=1.0 tempt_range=10.0
            panda attack_damage=6.0 follow_range=16.0 movement_speed=0.15000000596046448 tempt_range=10.0
            parrot attack_damage=3.0 flying_speed=0.4000000059604645 follow_range=16.0 max_health=6.0 movement_speed=0.20000000298023224 tempt_range=10.0
            phantom,slime attack_damage=2.0 follow_range=16.0
            pig follow_range=16.0 max_health=10.0 movement_speed=0.25 tempt_range=10.0
            piglin attack_damage=5.0 follow_range=16.0 max_health=16.0 movement_speed=0.3499999940395355
            piglin_brute attack_damage=7.0 follow_range=12.0 max_health=50.0 movement_speed=0.3499999940395355
            pillager attack_damage=5.0 follow_range=32.0 max_health=24.0 movement_speed=0.3499999940395355
            polar_bear attack_damage=6.0 follow_range=20.0 max_health=30.0 movement_speed=0.25 tempt_range=10.0
            rabbit attack_damage=3.0 follow_range=16.0 max_health=3.0 movement_speed=0.30000001192092896 tempt_range=10.0
            ravager attack_damage=12.0 attack_knockback=1.5 follow_range=32.0 knockback_resistance=0.75 max_health=100.0 movement_speed=0.3 step_height=1.0
            sheep follow_range=16.0 max_health=8.0 movement_speed=0.23000000417232513 tempt_range=10.0
            shulker follow_range=16.0 max_health=30.0
            silverfish attack_damage=1.0 follow_range=16.0 max_health=8.0 movement_speed=0.25
            skeleton_horse fall_damage_multiplier=0.5 follow_range=16.0 jump_strength=0.7 max_health=15.0 movement_speed=0.20000000298023224 safe_fall_distance=6.0 step_height=1.0 tempt_range=10.0
            sniffer follow_range=16.0 max_health=14.0 movement_speed=0.10000000149011612 tempt_range=10.0
            snow_golem follow_range=16.0 max_health=4.0 movement_speed=0.20000000298023224
            spider attack_damage=2.0 follow_range=16.0 max_health=16.0 movement_speed=0.30000001192092896
            strider follow_range=16.0 movement_speed=0.17499999701976776 tempt_range=10.0
            sulfur_cube follow_range=16.0 tempt_range=8.0
            tadpole follow_range=16.0 max_health=6.0 movement_speed=1.0 tempt_range=10.0
            turtle follow_range=16.0 max_health=30.0 movement_speed=0.25 step_height=1.0 tempt_range=10.0
            vex attack_damage=4.0 follow_range=16.0 max_health=14.0
            villager follow_range=16.0 movement_speed=0.5
            vindicator attack_damage=5.0 follow_range=12.0 max_health=24.0 movement_speed=0.3499999940395355
            wandering_trader follow_range=16.0
            warden attack_damage=30.0 attack_knockback=1.5 follow_range=24.0 knockback_resistance=1.0 max_health=500.0 movement_speed=0.30000001192092896
            witch attack_damage=2.0 follow_range=16.0 max_health=26.0 movement_speed=0.25
            wither armor=4.0 attack_damage=2.0 flying_speed=0.6000000238418579 follow_range=40.0 max_health=300.0 movement_speed=0.6000000238418579
            wolf attack_damage=4.0 follow_range=16.0 max_health=8.0 movement_speed=0.30000001192092896 tempt_range=10.0
            zombie_horse fall_damage_multiplier=0.5 follow_range=16.0 jump_strength=0.7 max_health=25.0 movement_speed=0.22499999403953552 safe_fall_distance=6.0 step_height=1.0 tempt_range=10.0
            zombie_nautilus attack_damage=3.0 follow_range=16.0 knockback_resistance=0.30000001192092896 max_health=15.0 movement_speed=1.100000023841858 tempt_range=10.0
            zombified_piglin armor=2.0 attack_damage=5.0 follow_range=35.0 movement_speed=0.23000000417232513 spawn_reinforcements=0.0
            player attack_damage=1.0 attack_speed=4.0 block_break_speed=1.0 block_interaction_range=4.5 luck=0.0 mining_efficiency=0.0 movement_speed=0.10000000149011612 sneaking_speed=0.3 submerged_mining_speed=0.2 sweeping_damage_ratio=0.0 waypoint_transmit_range=60000000.0 waypoint_receive_range=60000000.0
            """.strip().split("\n")) {
            String[] fields=line.split(" ");
            var values=new HashMap<>(common);
            for (int i=1;i<fields.length;i++) {
                String[] pair=fields[i].split("=");
                values.put(pair[0],Double.valueOf(pair[1]));
            }
            for (String species : fields[0].split(",")) VALUES.put(species,values);
        }
    }
}
