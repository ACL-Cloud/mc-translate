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
            case "forest","flower_forest","dark_forest","pale_garden" -> new Climate(.7f,.8f);
            case "birch_forest","old_growth_birch_forest" -> new Climate(.6f,.6f);
            case "jungle","bamboo_jungle","sparse_jungle" -> new Climate(.95f,.9f);
            case "taiga","old_growth_spruce_taiga","old_growth_pine_taiga" -> new Climate(.25f,.8f);
            case "swamp","mangrove_swamp" -> new Climate(.8f,.9f);
            case "plains","sunflower_plains","dripstone_caves" -> new Climate(.8f,.4f);
            case "meadow","cherry_grove" -> new Climate(.5f,.8f);
            case "desert","savanna","savanna_plateau","windswept_savanna","badlands","wooded_badlands","eroded_badlands" -> new Climate(2,0);
            default -> new Climate(name.contains("snow") || name.contains("frozen") || name.contains("ice_") ? 0 : .5f,.5f);
        };
    }
    public static Holder<Biome> of(org.bukkit.block.Biome biome) {
        return BuiltInRegistries.BIOME.getValue(Identifier.parse(biome.getKey().toString())).holder;
    }
    public float getBaseTemperature() { return climateSettings.temperature(); }
    public BiomeSpecialEffects getSpecialEffects() { return effects; }
}
