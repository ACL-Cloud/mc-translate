package me.gypopo.economyshopgui.versions.v26_4;

import io.papermc.paper.datacomponent.DataComponentType;
import java.nio.charset.StandardCharsets;
import java.util.*;
import me.gypopo.economyshopgui.VersionHandler;
import me.gypopo.economyshopgui.files.ConfigManager;
import me.gypopo.economyshopgui.files.Translatable;
import me.gypopo.economyshopgui.util.PotionTypes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.*;
import org.bukkit.potion.PotionEffect;
import static org.bukkit.persistence.PersistentDataType.*;

public final class v26_4 implements VersionHandler {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final GsonComponentSerializer JSON = GsonComponentSerializer.gson();
    private static NamespacedKey key(String path) {
        return new NamespacedKey("economyshopgui",HexFormat.of().formatHex(path.getBytes(StandardCharsets.UTF_8)));
    }
    private static <T> T get(ItemStack item,String name,PersistentDataType<?,T> type) {
        if (item == null || !item.hasItemMeta()) return null;
        var tags = item.getItemMeta().getPersistentDataContainer();
        var k = key(name);
        return tags.has(k,type) ? tags.get(k,type) : null;
    }
    private static <T> ItemStack set(ItemStack item,String name,PersistentDataType<?,T> type,T value) {
        var copy = item.clone();
        copy.editMeta(meta -> {
            var tags = meta.getPersistentDataContainer();
            if (value == null) tags.remove(key(name));
            else tags.set(key(name),type,value);
        });
        return copy;
    }
    private static DataComponentType component(String name) {
        NamespacedKey id = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return id == null ? null : Registry.DATA_COMPONENT_TYPE.get(id);
    }
    public boolean hasData(ItemStack item,String tag) {
        if (item == null || item.isEmpty()) return false;
        var type = component(tag);
        if (type != null && item.isDataOverridden(type)) return true;
        if (!item.hasItemMeta()) return false;
        var m = item.getItemMeta();
        return switch (tag.replace("minecraft:","")) {
            case "lore" -> m.hasLore();
            case "custom_name" -> m.hasDisplayName();
            case "custom_model_data" -> m.hasCustomModelData();
            case "damage" -> m instanceof Damageable d && d.hasDamage();
            case "enchantments" -> m.hasEnchants();
            case "unbreakable" -> m.isUnbreakable();
            case "custom_data" -> !m.getPersistentDataContainer().isEmpty();
            default -> m.getPersistentDataContainer().has(key(tag));
        };
    }
    public Object emptyList() { return new ArrayList<Component>(); }
    public String toNBT(String line) { return JSON.serialize(LEGACY.deserialize(line)); }
    public String getLoreAsNBT(ItemStack item) {
        List<Component> lines = item.lore();
        return lines == null || lines.isEmpty() ? "" : LEGACY.serialize(lines.getFirst());
    }
    public Object getNMSLore(ItemStack item) {
        var lines = item.lore();
        return lines == null ? emptyList() : new ArrayList<>(lines);
    }
    @SuppressWarnings("unchecked")
    private static List<Component> lines(Object lore) { return (List<Component>)lore; }
    private static Component parse(String s) {
        if (s.startsWith("{") || s.startsWith("[") || s.startsWith("\"")) {
            try { return JSON.deserialize(s); } catch (IllegalArgumentException ignored) {}
        }
        return LEGACY.deserialize(s);
    }
    public ItemStack applyNMSLore(ItemStack item,Object lore) {
        var copy = item.clone();
        copy.lore(lines(lore));
        return copy;
    }
    public void setItemLore(Object lore,String line,int index) { lines(lore).set(index,parse(line)); }
    public void addItemLore(Object lore,String line,int index) { lines(lore).add(index,parse(line)); }
    public void addItemLore(Object lore,String line) { lines(lore).add(parse(line)); }
    @SuppressWarnings("unchecked")
    public ItemStack setComponent(ItemStack item,String name,Object value) {
        var copy = item.clone();
        copy.editMeta(meta -> {
            switch (name.replace("minecraft:","")) {
                case "custom_name" -> meta.displayName(value instanceof Component c ? c : parse(value.toString()));
                case "lore" -> meta.lore(lines(value));
                case "unbreakable" -> meta.setUnbreakable(Boolean.parseBoolean(value.toString()));
                case "custom_model_data" -> meta.setCustomModelData(((Number)value).intValue());
                case "enchantment_glint_override" -> meta.setEnchantmentGlintOverride((Boolean)value);
                case "damage" -> { if (meta instanceof Damageable d) d.setDamage(((Number)value).intValue()); }
                default -> {
                    var type = component(name);
                    if (type instanceof DataComponentType.Valued<?> v)
                        copy.setData((DataComponentType.Valued<Object>)v,value);
                    else if (type instanceof DataComponentType.NonValued v) {
                        if (Boolean.FALSE.equals(value)) copy.unsetData(v);
                        else copy.setData(v);
                    } else meta.getPersistentDataContainer().set(key(name),STRING,value.toString());
                }
            }
        });
        return copy;
    }
    public ItemStack setNBTString(ItemStack item,String k,String value) { return set(item,k,STRING,value); }
    public String getNBTString(ItemStack item,String k) { return get(item,k,STRING); }
    public ItemStack setNBTInt(ItemStack item,String k,Integer value) { return set(item,k,INTEGER,value); }
    public Integer getNBTInt(ItemStack item,String k) { return get(item,k,INTEGER); }
    public ItemStack setPages(ItemStack item,String pages) { return set(item,"Pages",STRING,pages); }
    public String getPages(ItemStack item) { return get(item,"Pages",STRING); }
    public ItemStack setDisabledBackButton(ItemStack item) { return set(item,"disabledBackButton",BYTE,(byte)1); }
    public boolean isDisabledBackButton(ItemStack item) { return get(item,"disabledBackButton",BYTE) != null; }
    public ItemStack setPathToItem(ItemStack item,String path) { return set(item,"PathToItem",STRING,path); }
    public String getPathToItem(ItemStack item) { return get(item,"PathToItem",STRING); }
    public ItemStack setItemErrorToItem(ItemStack item) { return set(item,"ItemError",BYTE,(byte)1); }
    public Boolean hasItemError(ItemStack item) { return get(item,"ItemError",BYTE) != null; }
    public ItemStack addNBTPrices(ItemStack item,String path) {
        var config = ConfigManager.getShop(path.split("\\.",2)[0]);
        return set(set(item,"buy",DOUBLE,config.getDouble(path+".buy")),"sell",DOUBLE,config.getDouble(path+".sell"));
    }
    public double getBuyPrice(ItemStack item) { return Objects.requireNonNullElse(get(item,"buy",DOUBLE),0d); }
    public double getSellPrice(ItemStack item) { return Objects.requireNonNullElse(get(item,"sell",DOUBLE),0d); }
    public ItemStack getItemInHand(Player p) { return p.getInventory().getItemInMainHand(); }
    public String getTitle(Inventory inv) {
        for (var human : inv.getViewers()) if (human.getOpenInventory().getTopInventory() == inv)
            return human.getOpenInventory().getTitle();
        return inv instanceof org.mockbukkit.mockbukkit.inventory.InventoryMock m ? LEGACY.serialize(m.getTitle()) : "";
    }
    public void updateInventoryTitle(Player p,Translatable title) { p.getOpenInventory().setTitle(title.getLegacy()); }
    public ItemStack setSpawnerType(ItemStack item,String name) {
        var copy = set(item,"SpawnerType",STRING,name);
        if (copy.getItemMeta() instanceof BlockStateMeta meta && meta.getBlockState() instanceof CreatureSpawner spawner) {
            var type = Registry.ENTITY_TYPE.get(NamespacedKey.fromString(name.toLowerCase(Locale.ROOT)));
            if (type != null) {
                spawner.setSpawnedType(type);
                meta.setBlockState(spawner);
                copy.setItemMeta(meta);
            }
        }
        return copy;
    }
    public String getSpawnerType(ItemStack item) { return get(item,"SpawnerType",STRING); }
    public ItemStack getSpawnerToGive(EntityType type) { return setSpawnerType(new ItemStack(Material.SPAWNER),type.name()); }
    public ItemStack setOminousStrength(ItemStack item,Integer level) {
        var copy = item.clone();
        copy.editMeta(OminousBottleMeta.class,m -> m.setAmplifier(level));
        return copy;
    }
    public ItemStack setPotionType(ItemStack item,PotionTypes type) {
        var copy = item.clone();
        copy.editMeta(PotionMeta.class,m -> {
            var base = type.parsePotionType();
            if (base != null) m.setBasePotionType(base);
            else if (type.hasEffect()) m.addCustomEffect(new PotionEffect(type.parsePotionEffectType(),type.getDuration(),type.getAmplifier()),true);
        });
        return copy;
    }
    public Optional<PotionTypes> getBasePotion(ItemStack item) {
        if (item.getItemMeta() instanceof PotionMeta m && m.getBasePotionType() != null)
            return Optional.ofNullable(PotionTypes.matchPotionType(m.getBasePotionType()));
        return Optional.empty();
    }
    private static ItemStack comparable(ItemStack item,List<String> ignored) {
        var copy = item.clone();
        for (String path : ignored) {
            var type = component(path);
            if (type != null && copy.isDataOverridden(type)) copy.resetData(type);
        }
        copy.editMeta(m -> {
            var tags = m.getPersistentDataContainer();
            for (String path : ignored) {
                String name = path.replace("minecraft:","");
                switch (name) {
                    case "custom_name" -> m.displayName(null);
                    case "lore" -> m.lore(null);
                    case "damage" -> { if (m instanceof Damageable d) d.setDamage(0); }
                    case "custom_model_data" -> m.setCustomModelData(null);
                    case "unbreakable" -> m.setUnbreakable(false);
                    case "enchantments" -> m.removeEnchantments();
                    case "custom_data" -> new HashSet<>(tags.getKeys()).forEach(tags::remove);
                    default -> tags.remove(key(name.replaceFirst("^custom_data::","")));
                }
            }
        });
        return copy;
    }
    public boolean isSimilar(ItemStack a,ItemStack b,List<String> ignored) {
        if (a == null || b == null) return a == b;
        if (ignored == null || ignored.isEmpty()) return a.isSimilar(b);
        return comparable(a,ignored).isSimilar(comparable(b,ignored));
    }
}
