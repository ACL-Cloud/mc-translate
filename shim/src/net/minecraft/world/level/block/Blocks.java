package net.minecraft.world.level.block;

import java.util.concurrent.ConcurrentHashMap;

public final class Blocks {
    private static final ConcurrentHashMap<String,Block> CACHE = new ConcurrentHashMap<>();
    public static Block byName(String name) {
        return CACHE.computeIfAbsent(name,k -> {
            var def = nativehost.Blocks.of(k);
            if (def==null) return null;
            return k.endsWith("_stained_glass") ? new StainedGlassBlock(def) : new Block(def);
        });
    }
    public static final Block ACACIA_LEAVES=byName("acacia_leaves"),
        AIR=byName("air"),
        BUSH=byName("bush"),
        DARK_OAK_LEAVES=byName("dark_oak_leaves"),
        FERN=byName("fern"),
        GLASS=byName("glass"),
        GRASS_BLOCK=byName("grass_block"),
        JUNGLE_LEAVES=byName("jungle_leaves"),
        LARGE_FERN=byName("large_fern"),
        LEAF_LITTER=byName("leaf_litter"),
        MANGROVE_LEAVES=byName("mangrove_leaves"),
        MELON_STEM=byName("melon_stem"),
        OAK_LEAVES=byName("oak_leaves"),
        POTTED_FERN=byName("potted_fern"),
        PUMPKIN_STEM=byName("pumpkin_stem"),
        SHORT_GRASS=byName("short_grass"),
        SUGAR_CANE=byName("sugar_cane"),
        TALL_GRASS=byName("tall_grass"),
        VINE=byName("vine"),
        WHEAT=byName("wheat");
}
