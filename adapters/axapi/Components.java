package ROOT.axapi.nms.v26_4;

import ROOT.axapi.items.WrappedItemStack;
import ROOT.axapi.items.component.DataComponentImpl;
import ROOT.axapi.items.component.type.*;
import ROOT.axapi.items.components.DataComponent;
import ROOT.axapi.items.components.data.PotionContents;
import ROOT.axapi.items.components.data.TooltipDisplay;
import ROOT.axapi.items.nbt.CompoundTag;
import ROOT.axapi.utils.GameProfile;
import ROOT.axapi.utils.PlayerSkin;
import ROOT.axapi.utils.ResolvableProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

final class Components implements DataComponentImpl {
    private static final NamespacedKey DATA = new NamespacedKey("axapi","custom");
    private final Map<String,DataComponent<?>> types = new HashMap<>();
    DataComponent<?> lookup(String name) { return types.computeIfAbsent(name,k -> new Field<>(k,false)); }
    private record Field<T>(String getId,boolean legacy) implements DataComponent<T>, ROOT.axapi.items.component.DataComponent<T> {
        public void apply(Object stack,T value) { apply(stack instanceof WrappedItemStack w ? w : new Stack(stack),value); }
        public T get(Object stack) { return getData(stack instanceof WrappedItemStack w ? w : new Stack(stack)); }
        @SuppressWarnings("unchecked")
        public T getData(WrappedItemStack stack) {
            var item = stack.toBukkit();
            if (getId.equals("material")) return (T)item.getType();
            var m = item.getItemMeta();
            if (m == null) return null;
            Object result = switch (getId) {
                case "custom_name" -> m.displayName();
                case "item_name" -> m.itemName();
                case "item_model" -> m.getItemModel();
                case "tooltip_style" -> m.getTooltipStyle();
                case "max_stack_size" -> item.getMaxStackSize();
                case "max_damage" -> m instanceof Damageable d && d.hasMaxDamage() ? d.getMaxDamage() : (int)item.getType().getMaxDurability();
                case "damage" -> m instanceof Damageable d ? d.getDamage() : 0;
                case "repair_cost" -> m instanceof Repairable r ? r.getRepairCost() : 0;
                case "unbreakable" -> !m.isUnbreakable() ? null : legacy ? new Unbreakable(true) : Unit.INSTANCE;
                case "hide_tooltip" -> m.isHideTooltip() ? Unit.INSTANCE : null;
                case "tooltip_display" -> new TooltipDisplay(m.isHideTooltip(),List.of());
                case "enchantment_glint_override" -> m.hasEnchantmentGlintOverride() ? m.getEnchantmentGlintOverride() : null;
                case "lore" -> {
                    List<Component> lines = m.hasLore() ? m.lore() : List.of();
                    yield legacy ? new ItemLore(lines) : ROOT.axapi.items.components.data.ItemLore.create(lines);
                }
                case "dyed_color" -> m instanceof LeatherArmorMeta l ? legacy ? new DyedColor(l.getColor(),true)
                    : new ROOT.axapi.items.components.data.DyedItemColor(l.getColor().asRGB()) : null;
                case "custom_model_data" -> {
                    if (!m.hasCustomModelDataComponent()) yield null;
                    var d = m.getCustomModelDataComponent();
                    var colors = d.getColors().stream().map(Color::asARGB).toList();
                    yield legacy ? new CustomModelData(d.getStrings(),d.getFlags(),d.getFloats(),colors)
                        : new ROOT.axapi.items.components.data.CustomModelData(d.getFloats(),d.getFlags(),d.getStrings(),colors);
                }
                case "enchantments","stored_enchantments" -> {
                    var ench = getId.startsWith("stored") && m instanceof EnchantmentStorageMeta book ? book.getStoredEnchants() : m.getEnchants();
                    yield legacy ? new ItemEnchantments(new HashMap<>(ench),true)
                        : new ROOT.axapi.items.components.data.ItemEnchantments(new Object2IntArrayMap<>(ench));
                }
                case "profile" -> {
                    if (!(m instanceof SkullMeta skull) || skull.getPlayerProfile()==null) yield null;
                    var p = skull.getPlayerProfile();
                    var props = new ProfileProperties(p.getId(),p.getName());
                    p.getProperties().forEach(x -> props.put(x.getName(),new ProfileProperties.Property(x.getName(),x.getValue(),x.getSignature())));
                    yield legacy ? props : new ResolvableProfile(new GameProfile(p.getName(),p.getId(),props),
                        new PlayerSkin.Patch(Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty()));
                }
                case "custom_data" -> {
                    byte[] data = m.getPersistentDataContainer().get(DATA,PersistentDataType.BYTE_ARRAY);
                    yield data == null ? new Tags() : Binary.read(Unpooled.wrappedBuffer(data));
                }
                case "potion_type" -> m instanceof PotionMeta p ? p.getBasePotionType() : null;
                case "potion_contents" -> m instanceof PotionMeta p ? new PotionContents(Optional.ofNullable(p.getBasePotionType()),
                    p.hasColor() ? Optional.of(p.getColor().asRGB()) : Optional.empty(),p.getCustomEffects(),Optional.empty()) : null;
                case "rarity" -> !m.hasRarity() ? null : legacy ? Rarity.valueOf(m.getRarity().name())
                    : ROOT.axapi.items.components.data.Rarity.valueOf(m.getRarity().name());
                default -> null;
            };
            return (T)result;
        }
        public void apply(WrappedItemStack stack,T value) {
            var item = stack.toBukkit();
            if (getId.equals("material")) { item.setType((Material)value); return; }
            var m = item.getItemMeta();
            if (m == null) return;
            switch (getId) {
                case "custom_name" -> m.displayName((Component)value);
                case "item_name" -> m.itemName((Component)value);
                case "item_model" -> m.setItemModel(key(value));
                case "tooltip_style" -> m.setTooltipStyle(key(value));
                case "max_stack_size" -> m.setMaxStackSize((Integer)value);
                case "max_damage" -> { if (m instanceof Damageable d) d.setMaxDamage((Integer)value); }
                case "damage" -> { if (m instanceof Damageable d) d.setDamage(value == null ? 0 : (Integer)value); }
                case "repair_cost" -> { if (m instanceof Repairable r) r.setRepairCost(value == null ? 0 : (Integer)value); }
                case "unbreakable" -> m.setUnbreakable(value!=null);
                case "hide_tooltip" -> m.setHideTooltip(value!=null);
                case "tooltip_display" -> m.setHideTooltip(value instanceof TooltipDisplay d && d.hideTooltip());
                case "enchantment_glint_override" -> m.setEnchantmentGlintOverride((Boolean)value);
                case "lore" -> m.lore(value == null ? null : value instanceof ItemLore l ? l.lines() : ((ROOT.axapi.items.components.data.ItemLore)value).lines());
                case "dyed_color" -> {
                    if (m instanceof LeatherArmorMeta l) l.setColor(value == null ? null : value instanceof DyedColor c ? c.color()
                        : Color.fromRGB(((ROOT.axapi.items.components.data.DyedItemColor)value).rgb()));
                }
                case "custom_model_data" -> {
                    if (value == null) m.setCustomModelDataComponent(null);
                    else {
                        var d = m.getCustomModelDataComponent();
                        var model = value instanceof CustomModelData x ? new ROOT.axapi.items.components.data.CustomModelData(x.floats(),x.flags(),x.strings(),x.colors())
                            : (ROOT.axapi.items.components.data.CustomModelData)value;
                        d.setFloats(model.floats()); d.setFlags(model.flags()); d.setStrings(model.strings());
                        d.setColors(model.colors().stream().map(Color::fromARGB).toList());
                        m.setCustomModelDataComponent(d);
                    }
                }
                case "enchantments","stored_enchantments" -> {
                    EnchantmentStorageMeta book = getId.startsWith("stored") && m instanceof EnchantmentStorageMeta b ? b : null;
                    if (book != null) book.getStoredEnchants().keySet().forEach(book::removeStoredEnchant);
                    else m.removeEnchantments();
                    if (value != null) {
                        var entries = value instanceof ItemEnchantments e ? e.entrySet()
                            : ((ROOT.axapi.items.components.data.ItemEnchantments)value).enchantments().entrySet();
                        for (var entry : entries) {
                            if (book != null) book.addStoredEnchant(entry.getKey(),entry.getValue(),true);
                            else m.addEnchant(entry.getKey(),entry.getValue(),true);
                        }
                    }
                }
                case "profile" -> {
                    if (m instanceof SkullMeta skull) {
                        if (value == null) skull.setPlayerProfile(null);
                        else {
                            var props = value instanceof ProfileProperties x ? x : ((ResolvableProfile)value).getPartialProfile().properties();
                            var p = Bukkit.createProfileExact(props.uuid(),props.name());
                            props.properties().values().forEach(x -> p.setProperty(new ProfileProperty(x.name(),x.value(),x.signature())));
                            skull.setPlayerProfile(p);
                        }
                    }
                }
                case "custom_data" -> {
                    if (value == null) m.getPersistentDataContainer().remove(DATA);
                    else {
                        Buffer buf = new Buffer();
                        try {
                            buf.writeNBT((CompoundTag)value);
                            m.getPersistentDataContainer().set(DATA,PersistentDataType.BYTE_ARRAY,buf.bytes());
                        } finally { buf.release(); }
                    }
                }
                case "potion_type" -> { if (m instanceof PotionMeta p) p.setBasePotionType((PotionType)value); }
                case "potion_contents" -> {
                    if (m instanceof PotionMeta p && value instanceof PotionContents data) {
                        p.setBasePotionType(data.type().orElse(null));
                        p.setColor(data.color().map(Color::fromRGB).orElse(null));
                        p.clearCustomEffects();
                        data.effects().forEach(x -> p.addCustomEffect(x,true));
                    }
                }
                case "rarity" -> m.setRarity(value == null ? null : org.bukkit.inventory.ItemRarity.valueOf(((Enum<?>)value).name()));
            }
            item.setItemMeta(m);
        }
        private NamespacedKey key(Object v) { return v == null ? null : NamespacedKey.fromString(((Key)v).asString()); }
    }
    public ROOT.axapi.items.component.DataComponent<CompoundTag> customData() { return new Field<>("custom_data",true); }
    public ROOT.axapi.items.component.DataComponent<Integer> maxStackSize() { return new Field<>("max_stack_size",true); }
    public ROOT.axapi.items.component.DataComponent<Integer> maxDamage() { return new Field<>("max_damage",true); }
    public ROOT.axapi.items.component.DataComponent<Integer> damage() { return new Field<>("damage",true); }
    public ROOT.axapi.items.component.DataComponent<Unbreakable> unbreakable() { return new Field<>("unbreakable",true); }
    public ROOT.axapi.items.component.DataComponent<Component> customName() { return new Field<>("custom_name",true); }
    public ROOT.axapi.items.component.DataComponent<Component> itemName() { return new Field<>("item_name",true); }
    public ROOT.axapi.items.component.DataComponent<Key> itemModel() { return new Field<>("item_model",true); }
    public ROOT.axapi.items.component.DataComponent<ItemLore> lore() { return new Field<>("lore",true); }
    public ROOT.axapi.items.component.DataComponent<Rarity> rarity() { return new Field<>("rarity",true); }
    public ROOT.axapi.items.component.DataComponent<ItemEnchantments> enchantments() { return new Field<>("enchantments",true); }
    public ROOT.axapi.items.component.DataComponent<CustomModelData> customModelData() { return new Field<>("custom_model_data",true); }
    public ROOT.axapi.items.component.DataComponent<Unit> hideAdditionalTooltip() { return new Field<>("hide_additional_tooltip",true); }
    public ROOT.axapi.items.component.DataComponent<Unit> hideTooltip() { return new Field<>("hide_tooltip",true); }
    public ROOT.axapi.items.component.DataComponent<Integer> repairCost() { return new Field<>("repair_cost",true); }
    public ROOT.axapi.items.component.DataComponent<Unit> creativeSlotLock() { return new Field<>("creative_slot_lock",true); }
    public ROOT.axapi.items.component.DataComponent<Boolean> enchantmentGlintOverride() { return new Field<>("enchantment_glint_override",true); }
    public ROOT.axapi.items.component.DataComponent<Unit> intangibleProjectile() { return new Field<>("intangible_projectile",true); }
    public ROOT.axapi.items.component.DataComponent<ItemEnchantments> storedEnchantments() { return new Field<>("stored_enchantments",true); }
    public ROOT.axapi.items.component.DataComponent<ProfileProperties> profile() { return new Field<>("profile",true); }
    public ROOT.axapi.items.component.DataComponent<Material> material() { return new Field<>("material",true); }
    public ROOT.axapi.items.component.DataComponent<DyedColor> dyedColor() { return new Field<>("dyed_color",true); }
    public ROOT.axapi.items.component.DataComponent<PotionType> potionType() { return new Field<>("potion_type",true); }
    public ROOT.axapi.items.component.DataComponent<Key> tooltipStyle() { return new Field<>("tooltip_style",true); }
}
