import java.util.*;
import java.util.function.Consumer;
import nativehost.ItemData;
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

public class ItemsTest {
    static int checked;
    static final NamespacedKey KEY = new NamespacedKey("test","data");
    static final Component TEXT = Component.text("Café 😃",NamedTextColor.GOLD).append(Component.text("!",NamedTextColor.RED));
    static void require(boolean ok,String detail) { if(!ok) throw new AssertionError(detail); }
    static void check(ItemStack item) {
        var root=ItemData.save(item);
        var bytes=Nbt.bytes(root);
        var copy=ItemData.load(Nbt.compound(bytes));
        var again=ItemData.save(copy);
        String label=(checked+1)+" "+root;
        require(Nbt.equal(root,again),label+" -> "+again);
        require(item.isSimilar(copy) && copy.isSimilar(item),label+" similarity");
        require(item.equals(copy) && copy.equals(item),label+" equality");
        require(item.isSimilar(copy.clone()),label+" clone");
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
    public static void main(String[] args) {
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
            test(Material.IRON_AXE,m->((Repairable)m).setRepairCost(2));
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
            var patch=Map.of("minecraft:future",Map.of("ints",new int[]{1,2,3}),"!minecraft:rarity",Map.of(),
                "minecraft:custom_data",Map.of("outside",12L,"PublicBukkitValues",Map.of("test:data",42)));
            var unknown=ItemData.load(Map.of("id","minecraft:stone","count",3,"components",patch));
            require(Nbt.equal(patch,ItemData.save(unknown).get("components")),"raw patch");
            require(!unknown.isSimilar(new ItemStack(Material.STONE)),"unknown similarity");
            check(unknown);
            var modified=unknown.clone();
            modified.editMeta(m->m.displayName(TEXT));
            var changed=(Map<?,?>)ItemData.save(modified).get("components");
            patch.forEach((k,v)->require(Nbt.equal(v,changed.get(k)),k));
            check(modified);
            System.out.println("OK "+checked+" item round trips");
        } finally { MockBukkit.unmock(); }
    }
}
