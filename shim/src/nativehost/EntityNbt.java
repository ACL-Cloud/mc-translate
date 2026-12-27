package nativehost;

import java.lang.reflect.Field;
import com.destroystokyo.paper.SkinParts;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.mockbukkit.mockbukkit.inventory.data.TypedData;
import java.util.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.loot.LootTable;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.mockbukkit.mockbukkit.entity.*;

/** Bind raw mock storage, never Bukkit setters that may send events or live RPCs.
 * patch_mock.py uses these same declarations to instrument access to this storage. */
@SuppressWarnings({"unchecked","rawtypes","deprecation","removal"})
public final class EntityNbt implements org.mockbukkit.mockbukkit.util.EntitySnapshotMock.State {
    private record Binding(Field field, String parent, String key, Object fallback) {}
    private static final List<Binding> schema = new ArrayList<>();
    private static void bind(Class<?> type, String field, String path, Object fallback) {
        try {
            Field f=type.getDeclaredField(field);
            f.setAccessible(true);
            int i=path.indexOf('.');
            schema.add(new Binding(f,i<0?null:path.substring(0,i),path.substring(i+1),fallback));
        } catch(ReflectiveOperationException ex) { throw new ExceptionInInitializerError(ex); }
    }

    static {
        bind(DisplayMock.class,"interpolationDuration","interpolation_duration",0);
        bind(DisplayMock.class,"interpolationDelay","start_interpolation",0);
        bind(DisplayMock.class,"teleportDuration","teleport_duration",0);
        bind(DisplayMock.class,"viewRange","view_range",1f);
        bind(DisplayMock.class,"shadowRadius","shadow_radius",0f);
        bind(DisplayMock.class,"shadowStrength","shadow_strength",1f);
        bind(DisplayMock.class,"width","width",0f);
        bind(DisplayMock.class,"height","height",0f);
        bind(DisplayMock.class,"color","glow_color_override",-1);
        bind(DisplayMock.class,"brightness","brightness",null);
        bind(DisplayMock.class,"billboard","billboard","fixed");
        bind(DisplayMock.class,"transformation","transformation",Map.of());
        bind(TextDisplayMock.class,"text","text","");
        bind(TextDisplayMock.class,"textAlignment","alignment","center");
        bind(TextDisplayMock.class,"textOpacity","text_opacity",-1);
        bind(TextDisplayMock.class,"backgroundColor","background",null);
        bind(TextDisplayMock.class,"lineWidth","line_width",200);
        bind(TextDisplayMock.class,"isShadowed","shadow",0);
        bind(TextDisplayMock.class,"isSeeThrough","see_through",0);
        bind(TextDisplayMock.class,"isDefaultBackground","default_background",0);
        bind(ItemDisplayMock.class,"itemStack","item",Map.of());
        bind(ItemDisplayMock.class,"itemDisplayTransform","item_display","none");
        bind(BlockDisplayMock.class,"blockData","block_state",Map.of("Name","minecraft:air"));
        bind(InteractionMock.class,"lastAttack","attack",null);
        bind(InteractionMock.class,"lastInteraction","interaction",null);
        bind(InteractionMock.class,"responsive","response",0);
        bind(InteractionMock.class,"height","height",1f);
        bind(InteractionMock.class,"width","width",1f);
        bind(ArmorStandMock.class,"isSmall","Small",0);
        bind(ArmorStandMock.class,"hasBasePlate","NoBasePlate",0);
        bind(ArmorStandMock.class,"hasArms","ShowArms",0);
        bind(ArmorStandMock.class,"isMarker","Marker",0);
        bind(ArmorStandMock.class,"isVisible","Invisible",0);
        bind(ArmorStandMock.class,"headPose","Pose.Head",List.of(0,0,0));
        bind(ArmorStandMock.class,"bodyPose","Pose.Body",List.of(0,0,0));
        bind(ArmorStandMock.class,"leftArmPose","Pose.LeftArm",List.of(-10,0,-10));
        bind(ArmorStandMock.class,"rightArmPose","Pose.RightArm",List.of(-15,0,10));
        bind(ArmorStandMock.class,"leftLegPose","Pose.LeftLeg",List.of(-1,0,-1));
        bind(ArmorStandMock.class,"rightLegPose","Pose.RightLeg",List.of(1,0,1));
        bind(ItemFrameMock.class,"itemStack","Item",Map.of());
        bind(ItemFrameMock.class,"rotation","ItemRotation",0);
        bind(ItemFrameMock.class,"dropChance","ItemDropChance",1f);
        bind(ItemFrameMock.class,"visible","Invisible",0);
        bind(ItemFrameMock.class,"fixed","Fixed",0);
        bind(HangingMock.class,"facing","Facing",3);
        bind(PaintingMock.class,"art","variant","minecraft:kebab");
        bind(LivingEntityMock.class,"waypointStyle","locator_bar_icon.style","minecraft:default");
        bind(LivingEntityMock.class,"waypointColor","locator_bar_icon.color",null);
        bind(LivingEntityMock.class,"pickup0","CanPickUpLoot",0);
        bind(MobMock.class,"persistenceRequired","PersistenceRequired",0);
        bind(MobMock.class,"leftHanded","LeftHanded",0);
        bind(MobMock.class,"deathLoot","DeathLootTable",null);
        bind(MobMock.class,"deathSeed","DeathLootTableSeed",0L);
        bind(AbstractVillagerMock.class,"recipes","Offers.Recipes",List.of());
        bind(VillagerMock.class,"profession","VillagerData.profession","minecraft:none");
        bind(VillagerMock.class,"type","VillagerData.type","minecraft:plains");
        bind(VillagerMock.class,"level","VillagerData.level",1);
        bind(VillagerMock.class,"experienceLevel","Xp",0);
        bind(VillagerMock.class,"numberOfRestocksToday","RestocksToday",0);
        bind(ZombieVillagerMock.class,"profession","VillagerData.profession","minecraft:none");
        bind(ZombieVillagerMock.class,"type","VillagerData.type","minecraft:plains");
        bind(WanderingTraderMock.class,"despawnDelay","DespawnDelay",0);
        bind(WanderingTraderMock.class,"wanderTarget","WanderTarget",null);
        bind(AgeableMock.class,"age","Age",0);
        bind(AgeableMock.class,"ageLocked","AgeLocked",0);
        bind(AnimalsMock.class,"isInLoveTicks","InLove",0);
        bind(AnimalsMock.class,"breedCause","LoveCause",null);
        bind(TameableAnimalMock.class,"owner","Owner",null);
        bind(TameableAnimalMock.class,"tamed","Tame",0);
        bind(TameableAnimalMock.class,"sitting","Sitting",0);
        bind(AbstractHorseMock.class,"owner","Owner",null);
        bind(AbstractHorseMock.class,"tamed","Tame",0);
        bind(AbstractHorseMock.class,"domestication","Temper",0);
        bind(AbstractHorseMock.class,"isEating","EatingHaystack",0);
        bind(ChestedHorseMock.class,"hasChest","ChestedHorse",0);
        bind(WolfMock.class,"variant","variant","minecraft:pale");
        bind(WolfMock.class,"soundVariant","sound_variant","minecraft:classic");
        bind(WolfMock.class,"collarColor","CollarColor",14);
        bind(CatMock.class,"type","variant","minecraft:tabby");
        bind(CatMock.class,"soundVariant","sound_variant","minecraft:classic");
        bind(CatMock.class,"collarColour","CollarColor",14);
        bind(ParrotMock.class,"variant","Variant",0);
        bind(ParrotMock.class,"isTamed","Tame",0);
        bind(ParrotMock.class,"isSitting","Sitting",0);
        bind(ParrotMock.class,"animalTamer","Owner",null);
        bind(RabbitMock.class,"type","RabbitType",0);
        bind(RabbitMock.class,"moreCarrotTicks","MoreCarrotTicks",0);
        bind(AxolotlMock.class,"variant","Variant",0);
        bind(AxolotlMock.class,"fromBucket","FromBucket",0);
        bind(FrogMock.class,"variant","variant","minecraft:temperate");
        bind(LlamaMock.class,"color","Variant",0);
        bind(LlamaMock.class,"strength","Strength",1);
        bind(FoxMock.class,"foxType","Type","red");
        bind(FoxMock.class,"sitting","Sitting",0);
        bind(FoxMock.class,"sleeping","Sleeping",0);
        bind(FoxMock.class,"crouching","Crouching",0);
        bind(PandaMock.class,"mainGene","MainGene","normal");
        bind(PandaMock.class,"hiddenGene","HiddenGene","normal");
        bind(BeeMock.class,"nectar","HasNectar",0);
        bind(BeeMock.class,"hasStung","HasStung",0);
        bind(BeeMock.class,"grown","CropsGrownSincePollination",0);
        bind(BeeMock.class,"sincePollination","TicksSincePollination",0);
        bind(BeeMock.class,"cannotEnterHiveTicks","CannotEnterHiveTicks",0);
        bind(BeeMock.class,"anger","AngerTime",0);
        bind(BeeMock.class,"hive","hive_pos",null);
        bind(BeeMock.class,"flower","flower_pos",null);
        bind(GoatMock.class,"hasLeftHorn","HasLeftHorn",1);
        bind(GoatMock.class,"hasRightHorn","HasRightHorn",1);
        bind(GoatMock.class,"isScreaming","IsScreamingGoat",0);
        bind(SheepMock.class,"sheared","Sheared",0);
        bind(SheepMock.class,"color","Color",0);
        bind(PigMock.class,"hasSaddle","Saddle",0);
        bind(PigMock.class,"variant","variant","minecraft:temperate");
        bind(CowMock.class,"variant","variant","minecraft:temperate");
        bind(ChickenMock.class,"variant","variant","minecraft:temperate");
        bind(PigMock.class,"soundVariant","sound_variant","minecraft:classic");
        bind(CowMock.class,"soundVariant","sound_variant","minecraft:classic");
        bind(ChickenMock.class,"soundVariant","sound_variant","minecraft:classic");
        bind(ChickenMock.class,"isChickenJockey","IsChickenJockey",0);
        bind(ChickenMock.class,"eggTime","EggLayTime",6000);
        bind(MushroomCowMock.class,"variant","Type","red");
        bind(SnowmanMock.class,"derpMode","Pumpkin",1);
        bind(ShulkerMock.class,"peekAmount","Peek",0);
        bind(ShulkerMock.class,"attachedFace","AttachFace",0);
        bind(ShulkerMock.class,"dyeColor","Color",16);
        bind(EndermanMock.class,"carriedBlock","carriedBlockState",null);
        bind(PhantomMock.class,"size","Size",0);
        bind(SlimeMock.class,"size","Size",0);
        bind(TNTPrimedMock.class,"fuseTicks","fuse",80);
        bind(TNTPrimedMock.class,"blockData","block_state",Map.of("Name","minecraft:tnt"));
        bind(TNTPrimedMock.class,"explosionYield","explosion_power",4f);
        bind(FallingBlockMock.class,"blockState","BlockState",Map.of("Name","minecraft:sand"));
        bind(FallingBlockMock.class,"dropItem","DropItem",1);
        bind(FallingBlockMock.class,"canHurtEntities","HurtEntities",0);
        bind(FallingBlockMock.class,"damagePerBlock","FallHurtAmount",2f);
        bind(FallingBlockMock.class,"maximumDamage","FallHurtMax",40);
        bind(AreaEffectCloudMock.class,"customEffects","potion_contents.custom_effects",List.of());
        bind(AreaEffectCloudMock.class,"duration","Duration",600);
        bind(AreaEffectCloudMock.class,"waitTime","WaitTime",20);
        bind(AreaEffectCloudMock.class,"durationOnUse","DurationOnUse",0);
        bind(AreaEffectCloudMock.class,"reapplicationDelay","ReapplicationDelay",20);
        bind(AreaEffectCloudMock.class,"radius","Radius",3f);
        bind(AreaEffectCloudMock.class,"radiusOnUse","RadiusOnUse",0f);
        bind(AreaEffectCloudMock.class,"radiusPerTick","RadiusPerTick",0f);
        bind(AreaEffectCloudMock.class,"ownerId","Owner",null);
        bind(AreaEffectCloudMock.class,"potionType","potion_contents.potion",null);
        bind(AreaEffectCloudMock.class,"color","potion_contents.custom_color",0);
        bind(AreaEffectCloudMock.class,"particle","Particle.type","minecraft:entity_effect");
        bind(FireworkMock.class,"life","Life",0);
        bind(FireworkMock.class,"maxLife","LifeTime",0);
        bind(FireworkMock.class,"shotAtAngle","ShotAtAngle",0);
        bind(FireworkMock.class,"meta","FireworksItem",Map.of("id","minecraft:firework_rocket"));
        bind(AbstractArrowMock.class,"damage","damage",2d);
        bind(AbstractArrowMock.class,"critical","crit",0);
        bind(AbstractArrowMock.class,"pierceLevel","PierceLevel",0);
        bind(AbstractArrowMock.class,"pickupStatus","pickup",0);
        bind(AbstractArrowMock.class,"lifetime","life",0);
        bind(AbstractArrowMock.class,"pickup","item",null);
        bind(AbstractArrowMock.class,"hitSound","SoundEvent","minecraft:entity.arrow.hit");
        bind(SpectralArrowMock.class,"glowingTicks","Duration",200);
        bind(TridentMock.class,"dealtDamage","DealtDamage",0);
        bind(ThrownPotionMock.class,"potionItem","Item",Map.of("id","minecraft:splash_potion"));
        bind(MinecartMock.class,"displayBlock","DisplayState",null);
        bind(MinecartMock.class,"displayBlockOffset","DisplayOffset",6);
        bind(HopperMinecartMock.class,"enabled","Enabled",1);
        bind(PoweredMinecartMock.class,"fuel","Fuel",0);
        bind(PoweredMinecartMock.class,"xPush","PushX",0d);
        bind(PoweredMinecartMock.class,"zPush","PushZ",0d);
        bind(ExplosiveMinecartMock.class,"fuseTicks","fuse",-1);
        bind(ExplosiveMinecartMock.class,"power","explosion_power",4f);
        bind(ExplosiveMinecartMock.class,"speedFactor","explosion_speed_factor",1f);
        bind(EnderCrystalMock.class,"showBottom","ShowBottom",1);
        bind(EnderCrystalMock.class,"beamTarget","beam_target",null);
        bind(MannequinMock.class,"profile","profile",Map.of("name","Steve"));
        bind(MannequinMock.class,"skinParts","skin_parts",Map.of());
        bind(MannequinMock.class,"immovable","immovable",0);
        bind(MannequinMock.class,"mainHand","main_hand","right");
        bind(MannequinMock.class,"description","description",null);
        bind(VexMock.class,"limitedLifeTicks","LifeTicks",-1);
        bind(VexMock.class,"boundLocation","bound_pos",null);
        bind(AllayMock.class,"duplicationCoolDown","DuplicationCooldown",0L);
        bind(AllayMock.class,"canDuplicate","CanDuplicate",1);
        bind(CreeperMock.class,"maxFuseTicks","Fuse",30);
        bind(CreeperMock.class,"powered","powered",0);
        bind(CreeperMock.class,"ignited","ignited",0);
        bind(CreeperMock.class,"explosionRadius","ExplosionRadius",3);
        bind(ZombieMock.class,"baby","IsBaby",0);
        bind(ZombieMock.class,"breakDoors","CanBreakDoors",0);
        bind(ZombieMock.class,"conversionTime","DrownedConversionTime",-1);
        bind(SkeletonMock.class,"conversionTime","StrayConversionTime",-1);
        bind(SkeletonHorseMock.class,"isTrapped","SkeletonTrap",0);
        bind(SkeletonHorseMock.class,"trapTime","SkeletonTrapTime",0);
        bind(HoglinMock.class,"immuneToZombification","IsImmuneToZombification",0);
        bind(HoglinMock.class,"conversionTime","TimeInOverworld",-1);
        bind(PiglinAbstractMock.class,"isImmuneToZombification","IsImmuneToZombification",0);
        bind(PiglinAbstractMock.class,"isBaby","IsBaby",0);
        bind(PiglinAbstractMock.class,"conversionTime","TimeInOverworld",-1);
        bind(PigZombieMock.class,"anger","AngerTime",0);
        bind(TadpoleMock.class,"age","Age",0);
        bind(TadpoleMock.class,"agelock","AgeLocked",0);
        bind(DolphinMock.class,"moistness","Moistness",2400);
        bind(DolphinMock.class,"hasFish","GotFish",0);
        bind(BoggedMock.class,"sheared","sheared",0);
        bind(FishMock.class,"isFromBucket","FromBucket",0);
        bind(SalmonMock.class,"variant","type","medium");
        bind(IronGolemMock.class,"playerCreated","PlayerCreated",0);
        bind(PufferFishMock.class,"puffState","PuffState",0);
        bind(GlowSquidMock.class,"darkTicksRemaining","DarkTicksRemaining",0);
        bind(EndermiteMock.class,"life","Lifetime",0);
        bind(ItemMock.class,"owner","Owner",null);
        bind(ItemMock.class,"thrower","Thrower",null);
        bind(ZombieVillagerMock.class,"conversionStarter","ConversionPlayer",null);
        bind(ExperienceOrbMock.class,"count","Count",1);
        bind(ExperienceOrbMock.class,"experience","Value",0);
    }

    private static final ClassValue<List<Binding>> fields = new ClassValue<>() {
        protected List<Binding> computeValue(Class<?> type) {
            return schema.stream().filter(b->b.field.getDeclaringClass().isAssignableFrom(type)).toList();
        }
    };
    private static final List<BlockFace> faces=List.of(BlockFace.DOWN,BlockFace.UP,BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST);
    private static byte bit(boolean b) { return (byte)(b?1:0); }
    private static Map<String,Object> map(Object o) { return o instanceof Map ? (Map<String,Object>)o : Map.of(); }
    private static List<?> list(Object o) { return o instanceof List<?> l ? l : List.of(); }
    private static int i(Object o) { return o instanceof Number n ? n.intValue() : Boolean.TRUE.equals(o)?1:0; }
    private static float f(List<?> l,int j) { return ((Number)l.get(j)).floatValue(); }
    private static int[] uuid(UUID id) {
        long a=id.getMostSignificantBits(), b=id.getLeastSignificantBits();
        return new int[]{(int)(a>>>32),(int)a,(int)(b>>>32),(int)b};
    }
    private static UUID uuid(Object value) {
        if(value instanceof String s) return UUID.fromString(s);
        int[] a=(int[])value;
        return new UUID(((long)a[0]<<32)|Integer.toUnsignedLong(a[1]),((long)a[2]<<32)|Integer.toUnsignedLong(a[3]));
    }
    private static Object stack(ItemStack s) { return s==null || s.isEmpty()?Map.of():ItemData.save(s); }
    private static ItemStack item(Object o) {
        if(o instanceof String s) return ItemData.load(Map.of("id",s));
        return map(o).isEmpty()?ItemStack.empty():ItemData.load(map(o));
    }
    private static Map<String,Object> block(BlockData data) {
        String s=data.getAsString();
        int at=s.indexOf('[');
        if(at<0) return Map.of("Name",s);
        var props=new LinkedHashMap<String,Object>();
        for(String part:s.substring(at+1,s.length()-1).split(",")) {
            int eq=part.indexOf('=');
            if(eq>0) props.put(part.substring(0,eq),part.substring(eq+1));
        }
        return Map.of("Name",s.substring(0,at),"Properties",props);
    }
    private static BlockData block(Object o) {
        var m=map(o);
        var props=new StringJoiner(",","[","]").setEmptyValue("");
        map(m.get("Properties")).forEach((k,v)->props.add(k+"="+v));
        return Bukkit.createBlockData(m.getOrDefault("Name",o).toString()+props);
    }
    private static List<Float> vec(Vector3f v) { return List.of(v.x,v.y,v.z); }
    private static List<Float> quat(Quaternionf q) { return List.of(q.x,q.y,q.z,q.w); }
    private static Vector3f vec(Object o,float def) {
        var l=list(o);
        return l.size()==3?new Vector3f(f(l,0),f(l,1),f(l,2)):new Vector3f(def);
    }
    private static Quaternionf quat(Object o) {
        var l=list(o);
        return l.size()==4?new Quaternionf(f(l,0),f(l,1),f(l,2),f(l,3)):new Quaternionf();
    }
    /** What the merchant of a trade menu sells: level, experience, progress shown, restocks, recipes. Null for another menu. */
    static List<Object> offers(org.bukkit.inventory.Inventory menu) {
        if(!(menu instanceof org.bukkit.inventory.MerchantInventory m)) return null;
        var recipes=new LinkedHashMap<String,Object>();
        recipes.put("Recipes",m.getMerchant().getRecipes().stream().map(EntityNbt::recipe).toList());
        Villager v=m.getMerchant() instanceof Villager x?x:null;
        try { return List.of(v==null?1:v.getVillagerLevel(),v==null?0:v.getVillagerExperience(),v!=null,v!=null,Nbt.encode(recipes,true)); }
        catch(java.io.IOException ex) { throw new IllegalArgumentException(ex); }
    }
    private static Map<String,Object> recipe(MerchantRecipe r) {
        var m=new LinkedHashMap<String,Object>();
        var in=r.getIngredients();
        if(!in.isEmpty()) m.put("buy",stack(in.getFirst()));
        if(in.size()>1) m.put("buyB",stack(in.get(1)));
        m.put("sell",stack(r.getResult()));
        m.put("uses",r.getUses()); m.put("maxUses",r.getMaxUses());
        m.put("rewardExp",bit(r.hasExperienceReward())); m.put("xp",r.getVillagerExperience());
        m.put("priceMultiplier",r.getPriceMultiplier()); m.put("specialPrice",r.getSpecialPrice());
        m.put("demand",r.getDemand());
        return m;
    }
    private static MerchantRecipe recipe(Object o) {
        var m=map(o);
        var r=new MerchantRecipe(item(m.get("sell")),i(m.get("uses")),i(m.getOrDefault("maxUses",4)),
                i(m.getOrDefault("rewardExp",1))!=0,i(m.getOrDefault("xp",1)),((Number)m.getOrDefault("priceMultiplier",0)).floatValue());
        r.setDemand(i(m.get("demand"))); r.setSpecialPrice(i(m.get("specialPrice")));
        for(String key:List.of("buy","buyB")) if(m.containsKey(key) && !item(m.get(key)).isEmpty()) r.addIngredient(item(m.get(key)));
        return r;
    }
    private static boolean inverse(String k) { return k.equals("Invisible") || k.equals("NoBasePlate") || k.equals("Pumpkin"); }
    private static Object encode(Entity e,Binding b,Object v) {
        String k=b.key;
        if(k.equals("transformation") && v==null) v=((Display)e).getTransformation();
        if(v==null) return switch(k) {
            case "CanPickUpLoot" -> bit(e instanceof Player);
            case "Color" -> (byte)16;
            default -> null;
        };
        return switch(v) {
            case Boolean flag -> bit(flag ^ inverse(k));
            case Number n -> switch(k) {
                case "ExplosionRadius","Peek","PierceLevel" -> n.byteValue();
                case "life","Fuel","Fuse" -> n.shortValue();
                case "Size" -> e instanceof Slime?n.intValue()-1:n.intValue();
                case "damage" -> n.doubleValue()<0?2d:n.doubleValue();
                default -> n;
            };
            case Transformation t -> Map.of("translation",vec(t.getTranslation()),"scale",vec(t.getScale()),
                    "left_rotation",quat(t.getLeftRotation()),"right_rotation",quat(t.getRightRotation()));
            case Display.Brightness light -> Map.of("block",light.getBlockLight(),"sky",light.getSkyLight());
            case Color c -> k.equals("background")?c.asARGB():c.asRGB();
            case ResolvableProfile p -> TypedData.encode(DataComponentTypes.PROFILE,p,Material.PLAYER_HEAD);
            case SkinParts s -> Map.of("cape",bit(s.hasCapeEnabled()),"jacket",bit(s.hasJacketEnabled()),
                    "left_sleeve",bit(s.hasLeftSleeveEnabled()),"right_sleeve",bit(s.hasRightSleeveEnabled()),
                    "left_pants_leg",bit(s.hasLeftPantsEnabled()),"right_pants_leg",bit(s.hasRightPantsEnabled()),"hat",bit(s.hasHatsEnabled()));
            case Interaction.PreviousInteraction a -> Map.of("player",uuid(a.getPlayer().getUniqueId()),"timestamp",a.getTimestamp());
            case Component c -> ItemData.text(c);
            case BlockState s -> block(s.getBlockData());
            case BlockData d -> block(d);
            case ItemStack s -> stack(s);
            case FireworkMeta meta -> {
                var rocket=new ItemStack(Material.FIREWORK_ROCKET);
                rocket.setItemMeta(meta);
                yield stack(rocket);
            }
            case EulerAngle a -> List.of((float)Math.toDegrees(a.getX()),(float)Math.toDegrees(a.getY()),(float)Math.toDegrees(a.getZ()));
            case UUID id -> uuid(id);
            case AnimalTamer t -> uuid(t.getUniqueId());
            case Location l -> new int[]{l.getBlockX(),l.getBlockY(),l.getBlockZ()};
            case List<?> l -> k.equals("Recipes")?l.stream().map(r->recipe((MerchantRecipe)r)).toList()
                    :l.stream().map(p->effect((org.bukkit.potion.PotionEffect)p)).toList();
            case BlockFace face -> (byte)faces.indexOf(face);
            case DyeColor color -> color.getWoolData();
            case Keyed keyed -> keyed.getKey().asString();
            case Key key -> key.asString();
            case Enum<?> a -> switch(k) {
                case "Variant" -> a.ordinal();
                case "RabbitType" -> a==Rabbit.Type.THE_KILLER_BUNNY?99:a.ordinal();
                case "ItemRotation","pickup" -> (byte)a.ordinal();
                case "item_display" -> a.name().toLowerCase(Locale.ROOT).replace("_hand","hand");
                default -> a.name().toLowerCase(Locale.ROOT);
            };
            default -> throw new IllegalArgumentException(b.toString());
        };
    }

    private static Object decode(EntityMock e,Binding b,Object v) {
        if(v==null) return null;
        Class<?> t=b.field.getType();
        String k=b.key;
        int n=i(v);
        if(t==boolean.class || t==Boolean.class) return (n!=0)^inverse(k);
        if(t==int.class) return k.equals("Size") && e instanceof Slime?n+1:n;
        if(t==byte.class) return (byte)n;
        if(t==long.class) return ((Number)v).longValue();
        if(t==float.class) return ((Number)v).floatValue();
        if(t==double.class) return ((Number)v).doubleValue();
        if(t==UUID.class) return uuid(v);
        if(t==AnimalTamer.class || t==OfflinePlayer.class) return Bukkit.getOfflinePlayer(uuid(v));
        if(t==Location.class) {
            int[] p=(int[])v;
            return new Location(e.stateWorld(),p[0],p[1],p[2]);
        }
        if(t==ItemStack.class) return item(v);
        if(t==FireworkMeta.class) return item(v).getItemMeta();
        if(t==BlockData.class) return block(v);
        if(t==BlockState.class) return block(v).createBlockState();
        if(t==Color.class) return k.equals("background")?Color.fromARGB(n):Color.fromRGB(n&0xffffff);
        if(t==Component.class) return ItemData.component(v);
        if(t==Key.class) return Key.key(v.toString());
        if(t==LootTable.class) return loot(v.toString());
        if(t==List.class) return k.equals("Recipes")?list(v).stream().map(EntityNbt::recipe).toList()
                :list(v).stream().map(EntityNbt::effect).toList();
        if(t==EulerAngle.class) {
            var l=list(v);
            return new EulerAngle(Math.toRadians(f(l,0)),Math.toRadians(f(l,1)),Math.toRadians(f(l,2)));
        }
        var m=map(v);
        if(t==Interaction.PreviousInteraction.class) return new InteractionMock.PreviousInteractionMock(
                Bukkit.getOfflinePlayer(uuid(m.get("player"))),((Number)m.get("timestamp")).longValue());
        if(t==ResolvableProfile.class) return TypedData.decode(DataComponentTypes.PROFILE,v,null);
        if(t==SkinParts.class) {
            var parts=SkinParts.allParts();
            parts.setCapeEnabled(i(m.getOrDefault("cape",1))!=0);
            parts.setJacketEnabled(i(m.getOrDefault("jacket",1))!=0);
            parts.setLeftSleeveEnabled(i(m.getOrDefault("left_sleeve",1))!=0);
            parts.setRightSleeveEnabled(i(m.getOrDefault("right_sleeve",1))!=0);
            parts.setLeftPantsEnabled(i(m.getOrDefault("left_pants_leg",1))!=0);
            parts.setRightPantsEnabled(i(m.getOrDefault("right_pants_leg",1))!=0);
            parts.setHatsEnabled(i(m.getOrDefault("hat",1))!=0);
            return parts;
        }
        if(t==Display.Brightness.class) return m.isEmpty()?null:new Display.Brightness(i(m.get("block")),i(m.get("sky")));
        if(t==Transformation.class && v instanceof List<?> matrix && matrix.size()==16) {
            var mat=new org.joml.Matrix4f();
            for(int j=0;j<16;j++) mat.set(j%4,j/4,f(matrix,j));
            return new Transformation(mat.getTranslation(new Vector3f()),mat.getUnnormalizedRotation(new Quaternionf()),
                    mat.getScale(new Vector3f()),new Quaternionf());
        }
        if(t==Transformation.class) return new Transformation(vec(m.get("translation"),0),quat(m.get("left_rotation")),
                vec(m.get("scale"),1),quat(m.get("right_rotation")));
        if(t==BlockFace.class && v instanceof Number) return faces.get(n);
        if(t==DyeColor.class && v instanceof Number) return DyeColor.getByWoolData((byte)n);
        if(t.isEnum()) {
            if(v instanceof Number) return t==Rabbit.Type.class && n==99?Rabbit.Type.THE_KILLER_BUNNY:t.getEnumConstants()[n];
            String name=v.toString().replace("minecraft:","").toUpperCase(Locale.ROOT);
            return Enum.valueOf((Class)t,name);
        }
        if(Keyed.class.isAssignableFrom(t)) {
            NamespacedKey key=NamespacedKey.fromString(v.toString());
            var registry=Bukkit.getRegistry((Class<? extends Keyed>)t);
            if(registry!=null && key!=null) return registry.get(key);
        }
        throw new IllegalArgumentException("Invalid "+k+" for "+t);
    }

    private static LootTable loot(String name) {
        var key=NamespacedKey.fromString(name);
        if(key==null) return null;
        return Bukkit.getLootTable(key);
    }
    private static final EquipmentSlot[] slots={EquipmentSlot.HAND,EquipmentSlot.FEET,EquipmentSlot.LEGS,
            EquipmentSlot.CHEST,EquipmentSlot.HEAD,EquipmentSlot.OFF_HAND,EquipmentSlot.BODY,EquipmentSlot.SADDLE};
    private static int locks(ArmorStand a,Integer mask) {
        int result=0;
        if(mask!=null) a.setDisabledSlots();
        for(int j=0;j<slots.length;j++) {
            var slot=slots[j];
            if(mask!=null && (mask&(1<<j))!=0) a.addDisabledSlots(slot);
            if(a.isSlotDisabled(slot)) result|=1<<j;
            for(var lock:ArmorStand.LockType.values()) {
                int bit=1<<(j+8*lock.ordinal());
                if(mask!=null) {
                    if((mask&bit)!=0) a.addEquipmentLock(slot,lock);
                    else a.removeEquipmentLock(slot,lock);
                }
                if(a.hasEquipmentLock(slot,lock)) result|=bit;
            }
        }
        return result;
    }

    private static void storage(InventoryHolder holder,Map<String,Object> m,boolean read,boolean full) {
        var inv=holder.getInventory();
        if(read) {
            if(full || m.containsKey("Items")) {
                var contents=new ItemStack[inv.getSize()];
                for(var entry:list(m.get("Items"))) {
                    int slot=i(map(entry).get("Slot"));
                    if(slot>=0 && slot<contents.length) contents[slot]=item(entry);
                }
                inv.setContents(contents);
            }
        } else {
            var items=new ArrayList<Object>();
            for(int j=0;j<inv.getSize();j++) {
                var s=inv.getItem(j);
                if(s==null || s.isEmpty()) continue;
                var entry=ItemData.save(s);
                entry.put("Slot",(byte)j);
                items.add(entry);
            }
            m.put("Items",items);
        }
        if(holder instanceof org.bukkit.loot.Lootable l) {
            if(read) {
                if(full || m.containsKey("LootTable")) l.setLootTable(m.get("LootTable") instanceof String s?loot(s):null);
                if(full || m.containsKey("LootTableSeed")) l.setSeed(((Number)m.getOrDefault("LootTableSeed",0)).longValue());
            } else {
                if(l.getLootTable()!=null) m.put("LootTable",l.getLootTable().getKey().asString());
                m.put("LootTableSeed",l.getSeed());
            }
        }
    }

    private static boolean live(Entity e,String key) {
        if(!(((EntityMock)e).entityLink instanceof NEntityLink)) return false;
        return switch(e.getType()) {
            case SHEEP -> key.equals("Color") || key.equals("Sheared");
            case ZOMBIE -> key.equals("IsBaby") || key.equals("CanBreakDoors");
            case SLIME -> key.equals("Size");
            case CREEPER -> key.equals("powered") || key.equals("ignited") || key.equals("ExplosionRadius");
            default -> false;
        };
    }

    static Map<String,Object> write(Entity e) {
        var out=new LinkedHashMap<String,Object>();
        transfer((EntityMock)e,out,false,false);
        return out;
    }
    static void read(Entity e,Map<String,Object> nbt) { read(e,nbt,false); }
    static void read(Entity e,Map<String,Object> nbt,boolean full) {
        transfer((EntityMock)e,nbt,true,full);
    }
    private static void transfer(EntityMock e,Map<String,Object> m,boolean read,boolean full) {
        synchronized(e) {
            e.stateDepth++;
            try {
                for(var b:fields.get(e.getClass())) {
                    if(live(e,b.key) || e instanceof PigZombie && b.key.equals("DrownedConversionTime")) continue;
                    if(read) {
                        var src=b.parent==null?m:map(m.get(b.parent));
                        Object raw=src.get(b.key);
                        if(raw==null && b.key.equals("fuse")) raw=m.get("Fuse");
                        if(raw==null && b.key.equals("Tame") && m.containsKey("Owner")) raw=1;
                        if(raw==null && !full) continue;
                        Object value=decode(e,b,raw==null?b.fallback:raw);
                        if(b.field.getType()==List.class) {
                            var dest=(List)b.field.get(e);
                            dest.clear(); dest.addAll((List)value);
                        } else b.field.set(e,value);
                    } else {
                        Object value=encode(e,b,b.field.get(e));
                        if(value==null) continue;
                        var dest=b.parent==null?m:map(m.computeIfAbsent(b.parent,k->new LinkedHashMap<>()));
                        dest.put(b.key,value);
                    }
                }
                if(e instanceof ArmorStand a) {
                    if(!read) m.put("DisabledSlots",locks(a,null));
                    else if(full || m.containsKey("DisabledSlots")) locks(a,i(m.get("DisabledSlots")));
                }
                if(e instanceof Horse h) {
                    if(!read) m.put("Variant",h.getColor().ordinal() | (h.getStyle().ordinal()<<8));
                    else if(full || m.containsKey("Variant")) {
                        int n=i(m.get("Variant"));
                        h.setColor(Horse.Color.values()[(n&255)%Horse.Color.values().length]);
                        h.setStyle(Horse.Style.values()[((n>>8)&255)%Horse.Style.values().length]);
                    }
                }
                if(e instanceof SkeletonMock skeleton && read && (full || m.containsKey("StrayConversionTime")))
                    skeleton.setConverting(i(m.getOrDefault("StrayConversionTime",-1))>=0);
                if(e instanceof Zombie zombie && !(e instanceof PigZombie)) {
                    String key=e instanceof ZombieVillager?"ConversionTime":"DrownedConversionTime";
                    if(!read && e instanceof ZombieVillager) m.put(key,m.remove("DrownedConversionTime"));
                    if(read && (full || m.containsKey(key))) zombie.setConversionTime(i(m.getOrDefault(key,-1)));
                }
                if(e instanceof Fox fox) {
                    if(!read) {
                        var trusted=new ArrayList<int[]>();
                        if(fox.getFirstTrustedPlayer()!=null) trusted.add(uuid(fox.getFirstTrustedPlayer().getUniqueId()));
                        if(fox.getSecondTrustedPlayer()!=null) trusted.add(uuid(fox.getSecondTrustedPlayer().getUniqueId()));
                        m.put("Trusted",trusted);
                    } else if(full || m.containsKey("Trusted")) {
                        var l=list(m.get("Trusted"));
                        fox.setFirstTrustedPlayer(l.isEmpty()?null:Bukkit.getOfflinePlayer(uuid(l.getFirst())));
                        fox.setSecondTrustedPlayer(l.size()<2?null:Bukkit.getOfflinePlayer(uuid(l.get(1))));
                    }
                }
                if(e instanceof Vex vex && read && (full || m.containsKey("LifeTicks"))) vex.setLimitedLifetime(m.containsKey("LifeTicks") && i(m.get("LifeTicks"))>=0);
                if(e instanceof Arrow a) {
                    if(read && (full || m.containsKey("item"))) {
                        var potion=map(map(map(m.get("item")).get("components")).get("minecraft:potion_contents"));
                        a.setColor(potion.containsKey("custom_color")?Color.fromRGB(i(potion.get("custom_color"))):null);
                        a.setBasePotionType(potion.get("potion") instanceof String id?Registry.POTION.get(NamespacedKey.fromString(id)):null);
                        a.clearCustomEffects();
                        for(var p:list(potion.get("custom_effects"))) a.addCustomEffect(effect(p),true);
                    } else if(!read && (a.getBasePotionType()!=null || a.hasCustomEffects() || a.getColor()!=null)) {
                        var arrow=new LinkedHashMap<>(map(m.get("item")));
                        arrow.put("id","minecraft:tipped_arrow");
                        arrow.putIfAbsent("count",1);
                        var components=map(arrow.computeIfAbsent("components",k->new LinkedHashMap<>()));
                        var potion=map(components.computeIfAbsent("minecraft:potion_contents",k->new LinkedHashMap<>()));
                        if(a.getBasePotionType()!=null) potion.put("potion",a.getBasePotionType().getKey().asString());
                        if(a.getColor()!=null) potion.put("custom_color",a.getColor().asRGB());
                        potion.put("custom_effects",a.getCustomEffects().stream().map(EntityNbt::effect).toList());
                        m.put("item",arrow);
                    }
                }
                if(e instanceof Minecart && !read) m.put("CustomDisplayTile",bit(m.containsKey("DisplayState")));
                if(e instanceof InventoryHolder inv && (e instanceof Minecart || e instanceof ChestBoat)) storage(inv,m,read,full);
            } catch(IllegalAccessException ex) { throw new IllegalStateException(ex); }
            finally { e.stateDepth--; }
        }
    }
    private static String slotName(EquipmentSlot slot) {
        return switch(slot) {
            case HAND -> "mainhand";
            case OFF_HAND -> "offhand";
            default -> slot.name().toLowerCase(Locale.ROOT);
        };
    }
    private static Map<String,Object> effect(org.bukkit.potion.PotionEffect p) {
        return Map.of("id",p.getType().getKey().asString(),"duration",p.getDuration(),"amplifier",p.getAmplifier(),
                "ambient",bit(p.isAmbient()),"show_particles",bit(p.hasParticles()),"show_icon",bit(p.hasIcon()));
    }
    private static org.bukkit.potion.PotionEffect effect(Object o) {
        var p=map(o);
        var type=Registry.MOB_EFFECT.get(NamespacedKey.fromString((String)p.get("id")));
        return new org.bukkit.potion.PotionEffect(type,i(p.get("duration")),i(p.get("amplifier")),i(p.get("ambient"))!=0,
                i(p.getOrDefault("show_particles",1))!=0,i(p.getOrDefault("show_icon",1))!=0);
    }
    private static final List<String> operations=List.of("add_value","add_multiplied_base","add_multiplied_total");
    private static List<Object> attributes(LivingEntity living) {
        List<Object> out=new ArrayList<>();
        for(var type:Registry.ATTRIBUTE) {
            var a=living.getAttribute(type);
            if(a==null) continue;
            var mods=a.getModifiers().stream().map(mod->Map.of("id",mod.getKey().asString(),
                    "amount",mod.getAmount(),"operation",operations.get(mod.getOperation().ordinal()))).toList();
            out.add(Map.of("id",type.getKey().asString(),"base",a.getBaseValue(),"modifiers",mods));
        }
        return out;
    }
    private static void attributes(LivingEntity living,List<?> values) {
        for(var entry:values) {
            var m=map(entry);
            var type=Registry.ATTRIBUTE.get(NamespacedKey.fromString((String)m.get("id")));
            if(type==null) continue;
            if(living.getAttribute(type)==null) ((LivingEntityMock)living).registerAttribute(type);
            var a=living.getAttribute(type);
            if(m.get("base") instanceof Number n) a.setBaseValue(n.doubleValue());
            for(var value:list(m.get("modifiers"))) {
                var mod=map(value);
                int op=operations.indexOf(mod.get("operation"));
                if(op>=0) a.addModifier(new AttributeModifier(NamespacedKey.fromString((String)mod.get("id")),
                        ((Number)mod.get("amount")).doubleValue(),AttributeModifier.Operation.values()[op]));
            }
        }
    }

    @Override public Map<String,Object> capture(Entity e) {
        return ((EntityMock)e).entityLink instanceof NEntityLink link?link.snapshot():null;
    }
    @Override public void extra(Entity e,Map<String,Object> m) {
        m.putAll(write(e));
        m.put("Tags",List.copyOf(e.getScoreboardTags()));
        m.put("FallDistance",e.getFallDistance());
        m.put("TicksFrozen",e.getFreezeTicks());
        if(!(e instanceof ArmorStand || e instanceof ItemFrame)) m.put("Invisible",bit(e.isInvisible()));
        if(e instanceof Item drop) m.put("PickupDelay",(short)drop.getPickupDelay());
        if(e instanceof LivingEntity living) {
            m.put("attributes",attributes(living));
            m.put("Air",(short)living.getRemainingAir());
            m.put("AbsorptionAmount",(float)living.getAbsorptionAmount());
            m.put("NoAI",bit(!living.hasAI()));
            m.put("active_effects",living.getActivePotionEffects().stream().map(EntityNbt::effect).toList());
            var gear=new LinkedHashMap<String,Object>();
            if(living.getEquipment()!=null) for(var slot:slots) {
                ItemStack s=living.getEquipment().getItem(slot);
                if(s!=null && !s.isEmpty()) gear.put(slotName(slot),stack(s));
            }
            m.put("equipment",gear);
        }
    }
    @Override public void restore(Entity e,Map<String,Object> m) {
        if(((EntityMock)e).entityLink instanceof NEntityLink link) {
            link.restore(m);
            return;
        }
        read(e,m,true);
        if(m.get("FallDistance") instanceof Number n) e.setFallDistance(n.floatValue());
        if(m.containsKey("TicksFrozen")) e.setFreezeTicks(i(m.get("TicksFrozen")));
        if(m.containsKey("Invisible")) e.setInvisible(i(m.get("Invisible"))!=0);
        if(e instanceof Item drop && m.containsKey("PickupDelay")) drop.setPickupDelay(i(m.get("PickupDelay")));
        for(var tag:list(m.get("Tags"))) e.addScoreboardTag((String)tag);
        if(e instanceof Item drop && m.containsKey("Item")) drop.setItemStack(item(m.get("Item")));
        if(e instanceof LivingEntity living) {
            attributes(living,list(m.get("attributes")));
            if(m.get("Health") instanceof Number n && n.doubleValue()>0) living.setHealth(Math.min(n.doubleValue(),living.getMaxHealth()));
            if(m.containsKey("Air")) living.setRemainingAir(i(m.get("Air")));
            if(m.get("AbsorptionAmount") instanceof Number n) living.setAbsorptionAmount(n.doubleValue());
            if(m.containsKey("NoAI")) living.setAI(i(m.get("NoAI"))==0);
            for(var p:list(m.get("active_effects"))) living.addPotionEffect(effect(p));
            var gear=map(m.get("equipment"));
            for(var slot:slots) if(gear.containsKey(slotName(slot))) living.getEquipment().setItem(slot,item(gear.get(slotName(slot))));
        }
    }
}
