package net.minecraft.world.level.biome;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class Biome {
    private record Climate(float temperature,float downfall) {}
    private final Climate climateSettings;
    private final BiomeSpecialEffects effects;
    private final Holder<Biome> holder=Holder.of(this);

    public Biome(String name) {
        effects=new BiomeSpecialEffects(name);
        climateSettings=switch (name) {
            case "grove" -> new Climate(-0.2f,0.8f);
            case "snowy_slopes" -> new Climate(-0.3f,0.9f);
            case "snowy_taiga" -> new Climate(-0.5f,0.4f);
            case "frozen_peaks","jagged_peaks" -> new Climate(-0.7f,0.9f);
            case "ice_caves" -> new Climate(0f,0f);
            case "frozen_ocean","frozen_river","ice_spikes","snowy_plains" -> new Climate(0f,0.5f);
            case "snowy_beach" -> new Climate(0.05f,0.3f);
            case "stony_shore","windswept_forest","windswept_gravelly_hills","windswept_hills" -> new Climate(0.2f,0.3f);
            case "old_growth_spruce_taiga","taiga" -> new Climate(0.25f,0.8f);
            case "old_growth_pine_taiga" -> new Climate(0.3f,0.8f);
            case "cherry_grove","meadow" -> new Climate(0.5f,0.8f);
            case "birch_forest","dappled_forest","old_growth_birch_forest" -> new Climate(0.6f,0.6f);
            case "dark_forest","flower_forest","forest","pale_garden" -> new Climate(0.7f,0.8f);
            case "beach","deep_dark","dripstone_caves","plains","sulfur_caves","sunflower_plains" -> new Climate(0.8f,0.4f);
            case "mangrove_swamp","swamp" -> new Climate(0.8f,0.9f);
            case "mushroom_fields" -> new Climate(0.9f,1f);
            case "sparse_jungle" -> new Climate(0.95f,0.8f);
            case "bamboo_jungle","jungle" -> new Climate(0.95f,0.9f);
            case "stony_peaks" -> new Climate(1f,0.3f);
            case "badlands","basalt_deltas","crimson_forest","desert","eroded_badlands","nether_wastes","savanna","savanna_plateau","soul_sand_valley","warped_forest","windswept_savanna","wooded_badlands" -> new Climate(2f,0f);
            default -> new Climate(.5f,.5f);
        };
    }
    public static Holder<Biome> of(org.bukkit.block.Biome biome) {
        return BuiltInRegistries.BIOME.getValue(Identifier.parse(biome.getKey().toString())).holder;
    }
    public float getBaseTemperature() { return climateSettings.temperature(); }
    public float getDownfall() { return climateSettings.downfall(); }
    public BiomeSpecialEffects getSpecialEffects() { return effects; }
}
