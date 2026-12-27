import java.util.*;
import java.util.function.Consumer;
import nativehost.ItemData;
import nativehost.Convert;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.text.Filtered;
import io.papermc.paper.datacomponent.item.*;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import org.bukkit.configuration.file.YamlConfiguration;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.inventory.data.Nbt;
import org.mockbukkit.mockbukkit.profile.PlayerProfileMock;

@SuppressWarnings({"deprecation","removal"})
public class ItemsTest {
    static int checked;
    static final NamespacedKey KEY = new NamespacedKey("test","data");
    static final Component TEXT = Component.text("Café 😃",NamedTextColor.GOLD).append(Component.text("!",NamedTextColor.RED));
    static void require(boolean ok,String detail) { if(!ok) throw new AssertionError(detail); }
    static void check(ItemStack item) {
        var root=ItemData.save(item);
        var wire=Convert.item(item);
        require(root.containsKey("components")?wire instanceof byte[]:wire instanceof List<?> l && l.size()==2,"link shape");
        require(item.equals(Convert.item(wire)),"link round trip "+root);
        var bytes=Nbt.bytes(root);
        var copy=ItemData.load(Nbt.compound(bytes));
        var again=ItemData.save(copy);
        String label=(checked+1)+" "+root;
        require(Nbt.equal(root,again),label+" -> "+again);
        require(item.isSimilar(copy) && copy.isSimilar(item),label+" similarity");
        require(item.equals(copy) && copy.equals(item),label+" equality");
        require(item.isSimilar(copy.clone()),label+" clone");
        require(item.equals(ItemStack.deserializeBytes(item.serializeAsBytes())),label+" bytes");
        require(item.equals(ItemStack.deserialize(item.serialize())),label+" configuration");
        require(Nbt.equal(root,Snbt.parse(Snbt.format(root))),label+" SNBT");
        if(item.getItemMeta().hasTool()) require(copy.getItemMeta().getTool().getRules().size()==1,"tool rule");
        if(item.getType()==Material.SHULKER_BOX) {
            var box=(org.bukkit.block.Container)((BlockStateMeta)copy.getItemMeta()).getBlockState();
            require(new ItemStack(Material.APPLE,8).equals(box.getInventory().getItem(5)),"box item");
        }
        var unsafe=(org.mockbukkit.mockbukkit.util.UnsafeValuesMock)Bukkit.getUnsafe();
        var json=unsafe.serializeItemAsJson(item);
        var decoded=unsafe.deserializeItemFromJson(com.google.gson.JsonParser.parseString(json.toString()).getAsJsonObject());
        require(item.equals(decoded),label+" JSON "+json);
        var parsed=Bukkit.getItemFactory().createItemStack(item.getType().getKey()+item.getItemMeta().getAsComponentString());
        require(item.isSimilar(parsed),label+" component string");
        try {
            var yaml=new YamlConfiguration();
            yaml.set("item",item);
            yaml.set("meta",item.getItemMeta());
            var other=new YamlConfiguration();
            other.loadFromString(yaml.saveToString());
            require(item.equals(other.getItemStack("item")),"YAML "+yaml.saveToString());
            require(item.getItemMeta().equals(other.get("meta")),label+" standalone meta YAML");
        } catch(org.bukkit.configuration.InvalidConfigurationException failure) {
            throw new AssertionError(label,failure);
        }
        checked++;
    }
    static void test(Material type,Consumer<ItemMeta> change) {
        var item=new ItemStack(type);
        var meta=item.getItemMeta();
        change.accept(meta);
        require(item.setItemMeta(meta),"meta "+type);
        require(ItemData.save(item).containsKey("components"),"missing component "+type+" #"+(checked+1));
        check(item);
    }
    static void api(ItemStack item) throws Exception {
        require(new ItemStack(Material.APPLE).getData(DataComponentTypes.FOOD).nutrition()==4,"default food");
        require(new ItemStack(Material.BEE_NEST).getData(DataComponentTypes.BLOCK_DATA)!=null,"default bee nest");
        var sword=new ItemStack(Material.DIAMOND_SWORD).getData(DataComponentTypes.TOOL);
        require(sword.rules().size()==3 && !sword.canDestroyBlocksInCreative(),"default sword tool tags");
        var patterns=new ItemStack(Material.FLOWER_BANNER_PATTERN).getData(DataComponentTypes.PROVIDES_BANNER_PATTERNS);
        require(patterns.resolve().contains(org.bukkit.block.banner.PatternType.FLOWER),"banner pattern tag");
        require(Nbt.equal(Snbt.parse("{x:0xFFub,y:0b101,z:123s,flag:bool(1),id:uuid('00000000-0000-0000-0000-000000000001')}"),
            Map.of("x",(byte)-1,"y",5,"z",(short)123,"flag",(byte)1,"id",new int[]{0,0,0,1})),"extended SNBT");
        var array=ItemStack.deserializeItemsFromBytes(ItemStack.serializeItemsAsBytes(new ItemStack[]{item,null,item.clone()}));
        require(array.length==3 && item.equals(array[0]) && (array[1]==null || array[1].isEmpty()) && item.equals(array[2]),"array");
        var unsafe=(org.mockbukkit.mockbukkit.util.UnsafeValuesMock)Bukkit.getUnsafe();
        require(item.equals(unsafe.deserializeItem(unsafe.serializeItem(item))),"unsafe bytes");
        var json=unsafe.serializeItemAsJson(item);
        require(item.equals(unsafe.deserializeItemFromJson(json)),"JSON "+json);
        var pdc=item.getPersistentDataContainer();
        require(pdc.get(KEY,PersistentDataType.INTEGER)==42,"PDC read");
        var target=pdc.getAdapterContext().newPersistentDataContainer();
        pdc.copyTo(target,true);
        require(target.get(KEY,PersistentDataType.INTEGER)==42,"PDC copy");
        var legacy=ItemStack.deserialize(Map.of("v",123,"type","APPLE","amount",4,"meta",new ItemStack(Material.APPLE).getItemMeta()));
        require(legacy.getType()==Material.APPLE && legacy.getAmount()==4,"legacy configuration");
        var old=unsafe.deserializeStack(Map.of("v",123,"type","STONE","meta",Map.of(
            "meta-type","UNSPECIFIC","display-name","Old Stone","lore",List.of("line one"),"enchants",Map.of("minecraft:mending",1))));
        require(old.getItemMeta().displayName().equals(Component.text("Old Stone")) && old.containsEnchantment(Enchantment.MENDING),"legacy meta map");
        var legacyYaml=new YamlConfiguration();
        legacyYaml.loadFromString("""
            old:
              ==: org.bukkit.inventory.ItemStack
              v: 123
              type: STONE
              meta:
                ==: ItemMeta
                meta-type: UNSPECIFIC
                display-name: Old Stone
                lore: [line one]
                enchants:
                  minecraft:mending: 1
            """);
        require(old.equals(legacyYaml.getItemStack("old")),"legacy YAML");
        String input="minecraft:stone[custom_name={text:'two words',bold:true},custom_data={nested:{a:[B;1b,-2b],b:[I;3,4],c:[L;5L]}},!minecraft:rarity]";
        var parsed=Bukkit.getItemFactory().createItemStack(input);
        require(parsed.getItemMeta().displayName().equals(Component.text("two words").decorate(net.kyori.adventure.text.format.TextDecoration.BOLD)),"name");
        require(parsed.equals(ArgumentTypes.itemStack().parse(new com.mojang.brigadier.StringReader(input+" end"))),"argument");
        require(parsed.equals(Bukkit.getItemFactory().createItemStack("stone"+parsed.getItemMeta().getAsComponentString())),"component string");
        require(Nbt.equal(Snbt.parse(parsed.getItemMeta().getAsString()),ItemData.save(parsed).get("components")),"as string");
        parsed.setData(DataComponentTypes.CUSTOM_NAME,TEXT);
        require(TEXT.equals(parsed.getItemMeta().displayName()),"typed name");
        parsed.setData(DataComponentTypes.FOOD,new FoodPropertiesMock(5,2f,true));
        require(parsed.getItemMeta().getFood().getNutrition()==5 && parsed.hasData(DataComponentTypes.FOOD),"typed food");
        parsed.setData(DataComponentTypes.UNBREAKABLE);
        parsed.setData(DataComponentTypes.CONSUMABLE,Consumable.consumable().consumeSeconds(2f).build());
        var loaded=ItemData.load(ItemData.save(parsed));
        require(loaded.getData(DataComponentTypes.CONSUMABLE).consumeSeconds()==2f && loaded.hasData(DataComponentTypes.UNBREAKABLE),"typed consumable");
        require(!loaded.hasData(DataComponentTypes.RARITY),"removed default");
        loaded.unsetData(DataComponentTypes.FOOD);
        require(!loaded.getItemMeta().hasFood() && !loaded.hasData(DataComponentTypes.FOOD),"unset food");
        loaded.resetData(DataComponentTypes.RARITY);
        require(loaded.hasData(DataComponentTypes.RARITY),"restored default");
        check(loaded);
        var book=new ItemStack(Material.WRITTEN_BOOK);
        var content=new WrittenBookContentMock(Filtered.of("Title","Filtered"),"A",1,
            List.of(Filtered.of(TEXT,Component.text("Alternative"))),true);
        book.setData(DataComponentTypes.WRITTEN_BOOK_CONTENT,content);
        var returned=ItemData.load(ItemData.save(book)).getData(DataComponentTypes.WRITTEN_BOOK_CONTENT);
        require("Filtered".equals(returned.title().filtered()) && Component.text("Alternative").equals(returned.pages().getFirst().filtered()),"filtered book");
        check(book);
        var map=new ItemStack(Material.FILLED_MAP);
        map.setData(DataComponentTypes.MAP_POST_PROCESSING,io.papermc.paper.item.MapPostProcessing.SCALE);
        require(ItemData.load(ItemData.save(map)).getData(DataComponentTypes.MAP_POST_PROCESSING)==io.papermc.paper.item.MapPostProcessing.SCALE,"transient map data");
        check(map);
        test(Material.BUNDLE,m->((BundleMeta)m).addItem(item));
    }

    public static void main(String[] args) throws Exception {
        MockBukkit.mock();
        try {
            check(new ItemStack(Material.STONE,42));
            test(Material.DIAMOND,m->m.displayName(TEXT));
            test(Material.STONE,m->m.itemName(Component.translatable("item.minecraft.apple")));
            test(Material.PAPER,m->m.lore(List.of(TEXT,Component.text("second"))));
            test(Material.DIAMOND_SWORD,m->m.addEnchant(Enchantment.SHARPNESS,4,true));
            test(Material.ENCHANTED_BOOK,m->((EnchantmentStorageMeta)m).addStoredEnchant(Enchantment.MENDING,1,true));
            test(Material.DIAMOND_PICKAXE,m->{var d=(Damageable)m; d.setDamage(7); d.setMaxDamage(90);});
            test(Material.SHIELD,m->m.setUnbreakable(true));
            test(Material.IRON_AXE,m->((org.bukkit.inventory.meta.Repairable)m).setRepairCost(2));
            test(Material.STICK,m->m.setCustomModelData(123));
            test(Material.STICK,m->{var d=m.getCustomModelDataComponent(); d.setStrings(List.of("a")); d.setFlags(List.of(true,false)); d.setColors(List.of(Color.AQUA)); m.setCustomModelDataComponent(d);});
            test(Material.STICK,m->m.setItemModel(KEY));
            test(Material.STICK,m->m.setEnchantmentGlintOverride(false));
            test(Material.STICK,m->m.setRarity(ItemRarity.EPIC));
            test(Material.STICK,m->m.setMaxStackSize(3));
            test(Material.STICK,m->m.addItemFlags(ItemFlag.HIDE_ENCHANTS,ItemFlag.HIDE_ATTRIBUTES));
            test(Material.STICK,m->m.addAttributeModifier(Attribute.ATTACK_DAMAGE,new AttributeModifier(KEY,2.5,AttributeModifier.Operation.ADD_NUMBER,EquipmentSlotGroup.MAINHAND)));
            test(Material.STICK,m->{var f=m.getFood(); f.setNutrition(4); f.setSaturation(1.5f); m.setFood(f);});
            test(Material.STICK,m->{var u=m.getUseCooldown(); u.setCooldownSeconds(2);u.setCooldownGroup(KEY);m.setUseCooldown(u);});
            test(Material.MILK_BUCKET,m->m.setUseRemainder(new ItemStack(Material.BUCKET)));
            test(Material.LEATHER_HELMET,m->((LeatherArmorMeta)m).setColor(Color.BLUE));
            test(Material.POTION,m->{var p=(PotionMeta)m;p.setColor(Color.GREEN);p.setBasePotionType(PotionType.HEALING);p.addCustomEffect(new PotionEffect(PotionEffectType.SPEED,80,2),true);});
            test(Material.WRITTEN_BOOK,m->{var b=(BookMeta)m;b.setAuthor("A");b.setTitle("B");b.addPages(TEXT);});
            test(Material.WRITABLE_BOOK,m->((BookMeta)m).addPage("one","two"));
            test(Material.BUNDLE,m->((BundleMeta)m).addItem(new ItemStack(Material.APPLE,2)));
            test(Material.CROSSBOW,m->((CrossbowMeta)m).addChargedProjectile(new ItemStack(Material.ARROW)));
            test(Material.PLAYER_HEAD,m->{var p=new PlayerProfileMock("tester",UUID.randomUUID());p.setProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures","e30="));((SkullMeta)m).setPlayerProfile(p);});
            var fire=FireworkEffect.builder().withColor(Color.RED).withFade(Color.YELLOW).trail(true).build();
            test(Material.FIREWORK_STAR,m->((FireworkEffectMeta)m).setEffect(fire));
            test(Material.FIREWORK_ROCKET,m->{var f=(FireworkMeta)m; f.addEffect(fire); f.setPower(2);});
            test(Material.FILLED_MAP,m->{var a=(MapMeta)m;a.setMapId(31);a.setColor(Color.WHITE);});
            test(Material.STICK,m->{
                var p=m.getPersistentDataContainer();
                p.set(KEY,PersistentDataType.LONG_ARRAY,new long[]{1,Long.MAX_VALUE});
                var nested=p.getAdapterContext().newPersistentDataContainer();
                nested.set(KEY,PersistentDataType.BYTE_ARRAY,new byte[]{-1,2});
                p.set(NamespacedKey.minecraft("nested"),PersistentDataType.TAG_CONTAINER,nested);
                p.set(NamespacedKey.minecraft("list"),PersistentDataType.LIST.strings(),List.of("x","y"));
            });
            test(Material.STICK,m->{var t=m.getTool();t.addRule(Material.STONE,3f,true);m.setTool(t);});
            test(Material.STICK,m->{var e=m.getEquippable();e.setSlot(EquipmentSlot.HEAD);e.setModel(KEY);m.setEquippable(e);});
            test(Material.WHITE_BANNER,m->((BannerMeta)m).addPattern(new org.bukkit.block.banner.Pattern(DyeColor.BLUE,org.bukkit.block.banner.PatternType.CROSS)));
            test(Material.SHIELD,m->((ShieldMeta)m).setBaseColor(DyeColor.BLACK));
            test(Material.DIAMOND_CHESTPLATE,m->((ArmorMeta)m).setTrim(new org.bukkit.inventory.meta.trim.ArmorTrim(
                org.bukkit.inventory.meta.trim.TrimMaterial.GOLD,org.bukkit.inventory.meta.trim.TrimPattern.SENTRY)));
            test(Material.SUSPICIOUS_STEW,m->((SuspiciousStewMeta)m).addCustomEffect(new PotionEffect(PotionEffectType.SPEED,80,0),true));
            test(Material.KNOWLEDGE_BOOK,m->((KnowledgeBookMeta)m).addRecipe(KEY));
            test(Material.SHULKER_BOX,m->{
                var a=(BlockStateMeta)m;
                var box=(org.bukkit.block.Container)a.getBlockState();
                box.getInventory().setItem(5,new ItemStack(Material.APPLE,8));
                a.setBlockState(box);
            });
            test(Material.AXOLOTL_BUCKET,m->((AxolotlBucketMeta)m).setVariant(org.bukkit.entity.Axolotl.Variant.BLUE));
            test(Material.TROPICAL_FISH_BUCKET,m->((TropicalFishBucketMeta)m).setBodyColor(DyeColor.ORANGE));
            test(Material.ARMOR_STAND,m->((com.destroystokyo.paper.inventory.meta.ArmorStandMeta)m).setSmall(true));
            test(Material.COW_SPAWN_EGG,m->((SpawnEggMeta)m).setCustomSpawnedType(org.bukkit.entity.EntityType.SHEEP));
            test(Material.COMPASS,m->((CompassMeta)m).setLodestoneTracked(false));
            test(Material.OMINOUS_BOTTLE,m->((OminousBottleMeta)m).setAmplifier(3));
            test(Material.GOAT_HORN,m->((MusicInstrumentMeta)m).setInstrument(Registry.INSTRUMENT.iterator().next()));
            var patch=Map.of("minecraft:future",Map.of("ints",new int[]{1,2,3}),"!minecraft:rarity",Map.of(),
                "minecraft:custom_data",Map.of("outside",12L,"PublicBukkitValues",Map.of("test:data",42)));
            var unknown=ItemData.load(Map.of("id","minecraft:stone","count",3,"components",patch));
            require(Nbt.equal(patch,ItemData.save(unknown).get("components")),"raw patch");
            require(!unknown.isSimilar(new ItemStack(Material.STONE)),"unknown similarity");
            check(unknown);
            var first=ItemData.load(Map.of("id","minecraft:stone","components",Map.of("minecraft:future",new long[]{1})));
            var second=ItemData.load(Map.of("id","minecraft:stone","components",Map.of("minecraft:future",new long[]{2})));
            require(!first.isSimilar(second) && !first.getItemMeta().equals(second.getItemMeta()),"opaque component equality");
            var exported=(long[])((Map<?,?>)ItemData.save(first).get("components")).get("minecraft:future");
            exported[0]=2;
            require(!first.isSimilar(second),"isolated component snapshot");
            test(Material.BEE_NEST,m->((org.mockbukkit.mockbukkit.inventory.meta.ItemMetaMock)m).setBlockData(Map.of("honey_level","3")));
            var modified=unknown.clone();
            modified.editMeta(m->m.displayName(TEXT));
            var changed=(Map<?,?>)ItemData.save(modified).get("components");
            patch.forEach((k,v)->require(Nbt.equal(v,changed.get(k)),k));
            check(modified);
            api(modified);
            int defaults=0;
            for(var type:Material.values()) {
                if(!type.isItem() || type.isAir()) continue;
                var stack=new ItemStack(type);
                for(var key:stack.getDataTypes()) if(key instanceof DataComponentType.Valued<?> kind) {
                    if(stack.getData(kind)==null) throw new AssertionError(type+" missing "+kind.getKey());
                    defaults++;
                }
            }
            System.out.println("OK "+checked+" item round trips, "+defaults+" default values");
        } finally { MockBukkit.unmock(); }
    }
}
