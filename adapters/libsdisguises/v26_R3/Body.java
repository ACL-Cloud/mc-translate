package me.libraryaddict.disguise.utilities.reflection.v26_R3;

import me.libraryaddict.disguise.utilities.DisguiseValues;
import me.libraryaddict.disguise.utilities.reflection.FakeBoundingBox;
import org.bukkit.entity.EntityType;

record Body(double health, double width, double height, double babyWidth, double babyHeight) {
    private Body(double health, double width, double height) { this(health, width, height, 0, 0); }

    DisguiseValues values(int interval) {
        var values = new DisguiseValues(health, interval);
        values.setAdultBox(new FakeBoundingBox(width, height, width));
        if (babyWidth > 0) values.setBabyBox(new FakeBoundingBox(babyWidth, babyHeight, babyWidth));
        return values;
    }

    // Pumpkin assets/entities.json, protocol 779. Several types have no MockBukkit dimensions.
    static Body of(EntityType type) {
        return switch (type) {
            case ACACIA_BOAT, ACACIA_CHEST_BOAT, BAMBOO_CHEST_RAFT, BAMBOO_RAFT, BIRCH_BOAT, BIRCH_CHEST_BOAT,
                CHERRY_BOAT, CHERRY_CHEST_BOAT, DARK_OAK_BOAT, DARK_OAK_CHEST_BOAT, JUNGLE_BOAT, JUNGLE_CHEST_BOAT,
                MANGROVE_BOAT, MANGROVE_CHEST_BOAT, OAK_BOAT, OAK_CHEST_BOAT, PALE_OAK_BOAT, PALE_OAK_CHEST_BOAT,
                POPLAR_BOAT, POPLAR_CHEST_BOAT, SPRUCE_BOAT, SPRUCE_CHEST_BOAT -> new Body(0, 1.375, 0.5625);
            case ALLAY -> new Body(20, 0.35, 0.6);
            case AREA_EFFECT_CLOUD -> new Body(0, 6, 0.5);
            case ARMADILLO -> new Body(12, 0.7, 0.65, 0.42, 0.39);
            case ARMOR_STAND -> new Body(20, 0.5, 1.975);
            case ARROW, EXPERIENCE_ORB, GLOW_ITEM_FRAME, ITEM_FRAME, PAINTING, SPECTRAL_ARROW, TRIDENT -> new Body(0, 0.5,
                0.5);
            case AXOLOTL -> new Body(14, 0.75, 0.42, 0.375, 0.21);
            case BAT, PARROT -> new Body(6, 0.5, 0.9);
            case BEE -> new Body(10, 0.55, 0.5, 0.275, 0.25);
            case BLAZE, MANNEQUIN, PLAYER -> new Body(20, 0.6, 1.8);
            case BLOCK_DISPLAY, INTERACTION, ITEM_DISPLAY, LIGHTNING_BOLT, MARKER, TEXT_DISPLAY -> new Body(0, 0, 0);
            case BOGGED, PARCHED -> new Body(16, 0.6, 1.99);
            case BREEZE -> new Body(30, 0.6, 1.77);
            case BREEZE_WIND_CHARGE, SHULKER_BULLET, SMALL_FIREBALL, WIND_CHARGE, WITHER_SKULL -> new Body(0, 0.3125,
                0.3125);
            case CAMEL -> new Body(32, 1.7, 2.375, 0.95, 1.4);
            case CAMEL_HUSK -> new Body(32, 1.7, 2.375);
            case CAT, OCELOT -> new Body(10, 0.6, 0.7, 0.3, 0.35);
            case CAVE_SPIDER -> new Body(12, 0.7, 0.5);
            case CHEST_MINECART, COMMAND_BLOCK_MINECART, FURNACE_MINECART, HOPPER_MINECART, MINECART, SPAWNER_MINECART,
                TNT_MINECART -> new Body(0, 0.98, 0.7);
            case CHICKEN -> new Body(4, 0.4, 0.7, 0.3, 0.4);
            case COD -> new Body(3, 0.5, 0.3);
            case COPPER_GOLEM -> new Body(12, 0.49, 0.98);
            case COW, MOOSHROOM -> new Body(10, 0.9, 1.4, 0.45, 0.7);
            case CREAKING -> new Body(1, 0.9, 2.7);
            case CREEPER -> new Body(20, 0.6, 1.7);
            case CUSHION -> new Body(0, 1, 0.25);
            case DOLPHIN -> new Body(10, 0.9, 0.6, 0.585, 0.39);
            case DONKEY -> new Body(53, 1.39648, 1.5, 0.698242, 0.75);
            case DRAGON_FIREBALL, FIREBALL -> new Body(0, 1, 1);
            case DROWNED, HUSK, VILLAGER, ZOMBIE, ZOMBIE_VILLAGER, ZOMBIFIED_PIGLIN -> new Body(20, 0.6, 1.95, 0.49,
                0.98);
            case EGG, ENDER_PEARL, EXPERIENCE_BOTTLE, EYE_OF_ENDER, FIREWORK_ROCKET, ICE_BALL, ITEM, LLAMA_SPIT,
                OMINOUS_ITEM_SPAWNER, SPLASH_POTION, LINGERING_POTION, SNOWBALL, FISHING_BOBBER -> new Body(0, 0.25,
                0.25);
            case ELDER_GUARDIAN -> new Body(80, 1.9975, 1.9975);
            case ENDERMAN -> new Body(40, 0.6, 2.9);
            case ENDERMITE, SILVERFISH -> new Body(8, 0.4, 0.3);
            case ENDER_DRAGON -> new Body(200, 16, 8);
            case END_CRYSTAL -> new Body(0, 2, 2);
            case EVOKER, PILLAGER, VINDICATOR -> new Body(24, 0.6, 1.95);
            case EVOKER_FANGS -> new Body(0, 0.5, 0.8);
            case FALLING_BLOCK, TNT -> new Body(0, 0.98, 0.98);
            case FOX -> new Body(10, 0.6, 0.7, 0.36, 0.42);
            case FROG -> new Body(10, 0.5, 0.5);
            case FROSTBITE -> new Body(24, 0.6, 1.95, 0.49, 0.98);
            case GHAST -> new Body(10, 4, 4);
            case HAPPY_GHAST -> new Body(20, 4, 4, 0.95, 0.95);
            case GIANT -> new Body(100, 3.6, 12);
            case GLOW_SQUID, SQUID -> new Body(10, 0.8, 0.8, 0.5, 0.5);
            case GOAT -> new Body(10, 0.9, 1.3, 0.45, 0.65);
            case GUARDIAN -> new Body(30, 0.85, 0.85);
            case HOGLIN, ZOGLIN -> new Body(40, 1.39648, 1.4, 0.75, 0.85);
            case HORSE -> new Body(53, 1.39648, 1.6, 0.977539, 1.12);
            case ILLUSIONER -> new Body(32, 0.6, 1.95);
            case IRON_GOLEM -> new Body(100, 1.4, 2.7);
            case LEASH_KNOT -> new Body(0, 0.375, 0.5);
            case LLAMA, TRADER_LLAMA -> new Body(53, 0.9, 1.87, 0.45, 0.935);
            case MAGMA_CUBE, SLIME -> new Body(20, 0.52, 0.52);
            case MULE -> new Body(53, 1.39648, 1.6, 0.698242, 0.8);
            case NAUTILUS -> new Body(15, 0.875, 0.95, 0.4375, 0.475);
            case PANDA -> new Body(20, 1.3, 1.25, 0.65, 0.625);
            case PHANTOM -> new Body(20, 0.9, 0.5);
            case PIG -> new Body(10, 0.9, 0.9, 0.45, 0.45);
            case PIGLIN -> new Body(16, 0.6, 1.95, 0.49, 0.98);
            case PIGLIN_BRUTE -> new Body(50, 0.6, 1.95);
            case POLAR_BEAR -> new Body(30, 1.4, 1.4, 0.7, 0.7);
            case PUFFERFISH -> new Body(3, 0.7, 0.7);
            case RABBIT -> new Body(3, 0.49, 0.6, 0.24, 0.4);
            case RAVAGER -> new Body(100, 1.95, 2.2);
            case SALMON -> new Body(3, 0.7, 0.4);
            case SHEEP -> new Body(8, 0.9, 1.3, 0.45, 0.65);
            case SHULKER -> new Body(30, 1, 1);
            case SKELETON, STRAY -> new Body(20, 0.6, 1.99);
            case SKELETON_HORSE -> new Body(15, 1.39648, 1.6, 0.977539, 1.12);
            case SNIFFER -> new Body(14, 1.9, 1.75, 0.95, 0.875);
            case SNOW_GOLEM -> new Body(4, 0.7, 1.9);
            case SPIDER -> new Body(16, 1.4, 0.9);
            case STRIDER -> new Body(20, 0.9, 1.7, 0.45, 0.85);
            case SULFUR_CUBE -> new Body(20, 0.49, 0.49, 0.49, 0.49);
            case TADPOLE -> new Body(6, 0.4, 0.3);
            case TROPICAL_FISH -> new Body(3, 0.5, 0.4);
            case TURTLE -> new Body(30, 1.2, 0.4, 0.36, 0.12);
            case VEX -> new Body(14, 0.4, 0.8);
            case WANDERING_TRADER -> new Body(20, 0.6, 1.95, 0.3, 0.975);
            case WARDEN -> new Body(500, 0.9, 2.9);
            case WITCH -> new Body(26, 0.6, 1.95);
            case WITHER -> new Body(300, 0.9, 3.5);
            case WITHER_SKELETON -> new Body(20, 0.7, 2.4);
            case WOLF -> new Body(8, 0.6, 0.85, 0.3, 0.425);
            case ZOMBIE_HORSE -> new Body(25, 1.39648, 1.6, 0.977539, 1.12);
            case ZOMBIE_NAUTILUS -> new Body(15, 0.875, 0.95);
            default -> throw new IllegalArgumentException(type.name());
        };
    }
}
