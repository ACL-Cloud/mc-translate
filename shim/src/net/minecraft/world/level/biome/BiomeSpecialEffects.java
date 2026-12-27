package net.minecraft.world.level.biome;

import java.util.Optional;

public record BiomeSpecialEffects(String name) {
    public enum GrassColorModifier {
        NONE, SWAMP, DARK_FOREST;
        public int modifyColor(double x,double z,int color) {
            return switch (this) {
                case NONE -> color;
                case SWAMP -> 0x6a7039;
                case DARK_FOREST -> ((color&0xfefefe)+0x28340a)>>1;
            };
        }
    }
    public GrassColorModifier grassColorModifier() {
        return name.contains("swamp") ? GrassColorModifier.SWAMP : name.equals("dark_forest") ? GrassColorModifier.DARK_FOREST : GrassColorModifier.NONE;
    }
    public Optional<Integer> grassColorOverride() {
        if (name.contains("badlands")) return Optional.of(0x90814d);
        if (name.equals("cherry_grove")) return Optional.of(0xb6db61);
        return Optional.empty();
    }
    public Optional<Integer> foliageColorOverride() {
        if (name.contains("badlands")) return Optional.of(0x9e814d);
        if (name.contains("swamp")) return Optional.of(0x6a7039);
        return grassColorOverride();
    }
    public Optional<Integer> dryFoliageColorOverride() { return Optional.empty(); }
    public int waterColor() {
        return switch (name) {
            case "swamp" -> 0x617b64;
            case "mangrove_swamp" -> 0x3a7a6a;
            case "warm_ocean" -> 0x43d5ee;
            case "lukewarm_ocean","deep_lukewarm_ocean" -> 0x45adf2;
            case "cold_ocean","deep_cold_ocean" -> 0x3d57d6;
            case "frozen_ocean","deep_frozen_ocean","frozen_river" -> 0x3938c9;
            case "cherry_grove" -> 0x5db7ef;
            default -> 0x3f76e4;
        };
    }
}
