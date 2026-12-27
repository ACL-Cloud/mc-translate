package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.placeholder.PlaceholderGroup;
import com.janboerman.invsee.spigot.api.template.PlayerInventorySlot;
import com.janboerman.invsee.spigot.internal.placeholder.SimplePlaceholderPalette;
import static com.janboerman.invsee.spigot.internal.placeholder.Placeholders.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Use the plugin's own text and lore formatting for both built-in themes. */
final class Palette extends SimplePlaceholderPalette {
    private static ItemStack marker(boolean icons,String color,Material icon,String label) {
        Material material = icons ? icon : Material.valueOf(color+"_STAINED_GLASS_PANE");
        return makeStack(material,and(name(label),HIDE_ATTRIBUTES));
    }

    Palette(boolean icons) {
        super(icons ? "icons" : "glass panes",
            marker(icons,"BLACK",Material.BARRIER,INACCESSIBLE),
            marker(icons,"LIGHT_BLUE",Material.CHAINMAIL_HELMET,HELMET),
            marker(icons,"LIGHT_BLUE",Material.CHAINMAIL_CHESTPLATE,CHESTPLATE),
            marker(icons,"LIGHT_BLUE",Material.CHAINMAIL_LEGGINGS,LEGGINGS),
            marker(icons,"LIGHT_BLUE",Material.CHAINMAIL_BOOTS,BOOTS),
            marker(icons,"YELLOW",Material.SHIELD,OFFHAND),
            marker(icons,"GRAY",Material.DIAMOND_HORSE_ARMOR,BODY),
            marker(icons,"ORANGE",Material.SADDLE,SADDLE),
            marker(icons,"WHITE",Material.STRUCTURE_VOID,CURSOR),
            marker(icons,"ORANGE",Material.CRAFTING_TABLE,CRAFTING),
            marker(icons,"GRAY",Material.ANVIL,ANVIL),
            marker(icons,"LIME",Material.EMERALD,MERCHANT),
            marker(icons,"BROWN",Material.CARTOGRAPHY_TABLE,CARTOGRAPHY),
            marker(icons,"BLUE",Material.ENCHANTING_TABLE,ENCHANTING_ITEM),
            marker(icons,"BLUE",Material.LAPIS_LAZULI,ENCHANTING_FUEL),
            marker(icons,"MAGENTA",Material.GRINDSTONE,GRINDSTONE),
            marker(icons,"PINK",Material.LOOM,LOOM),
            marker(icons,"GRAY",Material.SMITHING_TABLE,SMITHING_BASE),
            marker(icons,"GRAY",Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE,SMITHING_TEMPLATE),
            marker(icons,"GRAY",Material.NETHERITE_INGOT,SMITHING_ADDITION),
            marker(icons,"LIGHT_GRAY",Material.STONECUTTER,STONECUTTER),
            marker(icons,"CYAN",Material.GLASS_PANE,GENERIC));
    }

    public ItemStack getPersonalSlotPlaceholder(PlayerInventorySlot slot,PlaceholderGroup group) {
        return switch (group) {
            case CRAFTING -> crafting();
            case ANVIL -> anvil();
            case MERCHANT -> merchant();
            case CARTOGRAPHY -> cartography();
            case ENCHANTING -> slot==PlayerInventorySlot.PERSONAL_00 ? enchantingItem() : enchantingFuel();
            case GRINDSTONE -> grindstone();
            case LOOM -> loom();
            case SMITHING -> switch (slot) {
                case PERSONAL_00 -> smithingTemplate();
                case PERSONAL_01 -> smithingBase();
                default -> smithingAddition();
            };
            case STONECUTTER -> stonecutter();
            default -> inaccessible();
        };
    }
}
