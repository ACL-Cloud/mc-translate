package nativehost;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.*;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;

@SuppressWarnings({"deprecation","removal"})
public class EntityNbtTest {
    static final Random random=new Random(2641);
    static final Component text=Component.text("Café 😃",NamedTextColor.GOLD);
    static void check(boolean ok,Object message) { if(!ok) throw new AssertionError(message); }
    static EntityMock create(EntityType t) {
        var server=MockBukkit.getMock();
        if(t==EntityType.PLAYER) return server.addPlayer();
        if(t==EntityType.ITEM) return new ItemMock(server,UUID.randomUUID(),new ItemStack(Material.APPLE));
        return EntityTypesMock.createEntity(t.getEntityClass(),server);
    }
    static void randomize(Entity e) {
        int n=random.nextInt(1,60);
        if(e instanceof LivingEntity a) {
            a.setWaypointColor(Color.fromRGB(random.nextInt(0x1000000)));
            a.setWaypointStyle(NamespacedKey.minecraft("bowtie"));
            a.setCanPickupItems(random.nextBoolean());
        }
        if(e instanceof Mob a) {
            a.setLeftHanded(random.nextBoolean());
            a.setRemoveWhenFarAway(false);
            a.setSeed(random.nextLong());
            a.setLootTable(Bukkit.getLootTable(NamespacedKey.minecraft("entities/zombie")));
        }
        if(e instanceof AgeableMock a) { a.setAge(-n); a.setAgeLock(true); }
        if(e instanceof Display d) {
            d.setViewRange(random.nextFloat());
            d.setTeleportDuration(n);
            d.setBillboard(Display.Billboard.CENTER);
            d.setBrightness(new Display.Brightness(7,12));
            d.setTransformation(new Transformation(new Vector3f(1,2,3),new Quaternionf().rotateX(.3f),
                    new Vector3f(2,3,4),new Quaternionf().rotateY(.7f)));
        }
        if(e instanceof TextDisplay d) {
            d.text(text); d.setLineWidth(n); d.setTextOpacity((byte)-10); d.setSeeThrough(true);
            d.setBackgroundColor(Color.fromARGB(0x30201000));
        }
        if(e instanceof ItemDisplay d) {
            d.setItemStack(new ItemStack(Material.APPLE,n));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIRSTPERSON_LEFTHAND);
        }
        if(e instanceof BlockDisplay d) d.setBlock(Bukkit.createBlockData("minecraft:oak_log[axis=x]"));
        if(e instanceof Interaction d) { d.setResponsive(true); d.setInteractionWidth(random.nextFloat()); }
        if(e instanceof ArmorStand a) {
            a.setArms(true); a.setSmall(true); a.setVisible(false);
            a.setHeadPose(new EulerAngle(Math.PI/2,0,0)); a.addDisabledSlots(EquipmentSlot.HEAD);
            a.addEquipmentLock(EquipmentSlot.LEGS,ArmorStand.LockType.ADDING);
        }
        if(e instanceof ItemFrame a) { a.setItem(new ItemStack(Material.BOOK),false); a.setFixed(true); a.setRotation(Rotation.FLIPPED); }
        if(e instanceof Villager a) { a.setProfession(Villager.Profession.FARMER); a.setVillagerType(Villager.Type.DESERT); a.setVillagerLevel(3); }
        if(e instanceof Horse h) { h.setColor(Horse.Color.BLACK); h.setStyle(Horse.Style.WHITE); }
        if(e instanceof Wolf w) w.setCollarColor(DyeColor.BLUE);
        if(e instanceof Cat c) c.setCatType(Cat.Type.BLACK);
        if(e instanceof Sheep s) s.setColor(DyeColor.ORANGE);
        if(e instanceof Cow c) c.setVariant(Cow.Variant.COLD);
        if(e instanceof Pig p) p.setVariant(Pig.Variant.WARM);
        if(e instanceof Chicken c) { c.setVariant(Chicken.Variant.COLD); c.setEggLayTime(n); }
        if(e instanceof Frog f) f.setVariant(Frog.Variant.WARM);
        if(e instanceof Llama a) { a.setColor(Llama.Color.GRAY); a.setStrength(3); }
        if(e instanceof Axolotl a) { a.setFromBucket(true); a.setVariant(Axolotl.Variant.BLUE); }
        if(e instanceof Parrot a) a.setVariant(Parrot.Variant.CYAN);
        if(e instanceof Panda a) a.setHiddenGene(Panda.Gene.LAZY);
        if(e instanceof Bee a) { a.setHasNectar(true); a.setCannotEnterHiveTicks(n); }
        if(e instanceof Fox a) a.setFoxType(Fox.Type.SNOW);
        if(e instanceof Shulker a) a.setColor(DyeColor.BLUE);
        if(e instanceof Zombie a && !(e instanceof PigZombie)) a.setConversionTime(n);
        if(e instanceof PigZombie a) a.setAnger(n);
        if(e instanceof SkeletonMock a) { a.setConverting(true); a.setConversionTime(n); }
        if(e instanceof Phantom a) a.setSize(n);
        if(e instanceof Allay a) a.setDuplicationCooldown(n);
        if(e instanceof AreaEffectCloud c) { c.setRadius(2f); c.setDuration(n); c.addCustomEffect(
                new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED,n,1),true); }
        if(e instanceof Arrow a) { a.setBasePotionType(org.bukkit.potion.PotionType.WATER); a.setColor(Color.AQUA); }
        if(e instanceof Mannequin a) {
            a.setDescription(text); a.setImmovable(true);
            var skin=a.getSkinParts(); skin.setCapeEnabled(false); a.setSkinParts(skin);
        }
        if(e instanceof Rabbit r) r.setRabbitType(Rabbit.Type.THE_KILLER_BUNNY);
        if(e instanceof Goat g) g.setScreaming(true);
        if(e instanceof Slime s) s.setSize(n);
        if(e instanceof Creeper c) c.setMaxFuseTicks(n);
        if(e instanceof TNTPrimed t) t.setFuseTicks(n);
        if(e instanceof AbstractArrow a) { a.setDamage(random.nextDouble()); a.setCritical(true); }
        if(e instanceof Enderman a) a.setCarriedBlock(Material.STONE.createBlockData());
        if(e instanceof Minecart a) { a.setDisplayBlockData(Material.DIAMOND_BLOCK.createBlockData()); a.setDisplayBlockOffset(n); }
        if(e instanceof InventoryHolder h && (e instanceof Minecart || e instanceof ChestBoat)) h.getInventory().setItem(2,new ItemStack(Material.APPLE,n));
    }
    static int getters;
    static final Set<String> properties=Set.of(("Age AgeLock Arms BasePlate Marker HeadPose Small Visible DisabledSlots "+
        "InterpolationDuration TeleportDuration ViewRange DisplayWidth DisplayHeight Brightness Billboard Transformation "+
        "LineWidth TextOpacity SeeThrough Shadowed Alignment BackgroundColor Text ItemDisplayTransform Block InteractionWidth "+
        "Responsive ItemRotation Fixed Art Profession VillagerType VillagerLevel VillagerExperience LeftHanded CanPickupItems "+
        "WaypointStyle WaypointColor RemoveWhenFarAway Seed LootTable Color Style CatType CollarColor Variant SoundVariant "+
        "EggLayTime Strength FromBucket HiddenGene MainGene CannotEnterHiveTicks Nectar FoxType ConversionTime Converting Anger "+
        "DuplicationCooldown MaxFuseTicks ExplosionRadius CarriedBlock Critical PickupStatus PierceLevel DisplayBlockData "+
        "DisplayBlockOffset RabbitType Screaming Description Immovable BasePotionType CustomEffects").split(" "));
    static void compare(Entity a,Entity b) throws Exception {
        for(var method:a.getClass().getMethods()) {
            String name=method.getName();
            if(method.getParameterCount()!=0 || method.isBridge() || java.lang.reflect.Modifier.isStatic(method.getModifiers())) continue;
            if(!properties.contains(name.replaceFirst("^(get|is|has)",""))) continue;
            if(name.equals("getVariant") && a instanceof AbstractHorse) continue;
            if(name.equals("getConversionTime") && a instanceof PigZombie) continue;
            Object before=method.invoke(a), after=method.invoke(b);
            check(Objects.deepEquals(before,after),a.getType()+" "+name+" "+before+" != "+after);
            getters++;
        }
    }
    static void roundTrip(EntityType t) throws Exception {
        var a=create(t);
        var b=create(t);
        check(a!=null && b!=null,t);
        randomize(a);
        var m=EntityNbt.write(a);
        EntityNbt.read(b,Nbt.decode(Nbt.encode(m,false),false),true);
        var copy=EntityNbt.write(b);
        check(Nbt.equal(m,copy),t+" "+Snbt.format(m)+" != "+Snbt.format(copy));
        compare(a,b);
        if(t!=EntityType.PLAYER) {
            var snap=Bukkit.getEntityFactory().createEntitySnapshot(a.getAsString());
            var clone=snap.createEntity(a.getWorld());
            check(snap.getEntityType()==t && !a.getUniqueId().equals(clone.getUniqueId()),t);
            check(Nbt.equal(m,EntityNbt.write(clone)),t+" snapshot");
        }
        if(a instanceof Display d) check(d.getTransformation().equals(((Display)b).getTransformation()),t);
        if(a instanceof LivingEntity l) check(l.getWaypointColor().equals(((LivingEntity)b).getWaypointColor()),t);
        if(a instanceof Mob mob) check(mob.getSeed()==((Mob)b).getSeed(),t);
        if(a instanceof ArmorStand) check(((ArmorStand)b).getHeadPose().getX()==Math.PI/2,t);
        if(a instanceof TextDisplay) check(text.equals(((TextDisplay)b).text()),t);
    }

    static class Fake extends NEntityLink {
        int reads;
        final Map<String,Object> server=new HashMap<>();
        final List<Map<String,Object>> sent=new ArrayList<>();
        Fake(EntityMock e) { super(e,List.of()); e.entityLink=this; }
        @Override Object request(String op,Object... args) {
            try {
                if(op.equals("nbt")) { reads++; return Nbt.encode(server,false); }
                check(op.equals("merge"),op);
                var patch=Nbt.decode((byte[])args[0],false);
                sent.add(patch); server.putAll(patch); return null;
            } catch(java.io.IOException ex) { throw new AssertionError(ex); }
        }
    }
    static void link() throws Exception {
        var d=(TextDisplayMock)create(EntityType.TEXT_DISPLAY);
        var link=new Fake(d);
        link.server.put("line_width",90);
        NEntityLink.flush();
        check(link.reads==0 && link.sent.isEmpty(),"untouched");
        check(d.getLineWidth()==90,"load");
        d.setLineWidth(90);
        NEntityLink.flush();
        check(link.sent.isEmpty(),"same value");
        d.setLineWidth(100); d.setLineWidth(120);
        var thread=Thread.ofPlatform().start(()->d.text(text));
        thread.join();
        NEntityLink.flush(); NEntityLink.flush();
        check(link.reads==1 && link.sent.size()==1 && link.sent.getFirst().keySet().equals(Set.of("text","line_width")),link.sent);
        Main.ticks++;
        link.server.remove("line_width");
        check(d.getLineWidth()==200 && text.equals(d.text()) && link.reads==2,"full refresh");
        EntityNbt.read(d,Map.of("line_width",60));
        check(d.getLineWidth()==60 && d.text().equals(text),"partial read");
    }
    static void batch() {
        var links=new ArrayList<Fake>();
        for(int j=0;j<200;j++) {
            var d=(TextDisplayMock)create(EntityType.TEXT_DISPLAY);
            links.add(new Fake(d));
            d.text(Component.text(j)); d.text(text); d.setLineWidth(100+j);
        }
        NEntityLink.flush();
        for(var l:links) check(l.reads==1 && l.sent.size()==1,l.sent);
    }
    static void fixtures() {
        var stand=(ArmorStand)create(EntityType.ARMOR_STAND);
        EntityNbt.read(stand,Map.of("Small",(byte)1,"Pose",Map.of("Head",List.of(90f,0f,0f)),"DisabledSlots",1<<10),true);
        check(stand.isSmall() && stand.getHeadPose().getX()==Math.PI/2 && stand.hasEquipmentLock(
                EquipmentSlot.LEGS,ArmorStand.LockType.REMOVING_OR_CHANGING),"pose and locks");
        var villager=(VillagerMock)create(EntityType.VILLAGER);
        var link=new Fake(villager);
        link.server.put("VillagerData",Map.of("type","minecraft:desert","profession","minecraft:farmer","level",2));
        villager.setVillagerLevel(3);
        check(villager.getProfession()==Villager.Profession.FARMER && villager.getVillagerType()==Villager.Type.DESERT,"hydrate before setter");
        NEntityLink.flush();
        check(link.sent.size()==1 && link.sent.getFirst().keySet().equals(Set.of("VillagerData")),link.sent);
        var d=(TextDisplayMock)create(EntityType.TEXT_DISPLAY);
        var remote=new Fake(d);
        remote.server.put("Pos",List.of(1d,2d,3d));
        remote.server.put("UUID",new int[]{1,2,3,4});
        remote.server.put("Tags",List.of("kept"));
        d.text(text);
        var snapshot=d.createSnapshot();
        var copy=(TextDisplay)snapshot.createEntity(Bukkit.getWorlds().getFirst());
        check(copy.getLocation().getY()==2 && copy.getScoreboardTags().contains("kept") && text.equals(copy.text()),snapshot);
        NEntityLink.flush();
        check(remote.reads==1 && remote.sent.size()==1 && remote.sent.getFirst().keySet().equals(Set.of("text")),remote.sent);
    }
    static void snapshots(World world) {
        var d=(TextDisplay)create(EntityType.TEXT_DISPLAY);
        randomize(d);
        d.customName(text);
        var snap=Bukkit.getEntityFactory().createEntitySnapshot(d.getAsString());
        check(snap.getEntityType()==EntityType.TEXT_DISPLAY,snap);
        var copy=(TextDisplay)snap.createEntity(world);
        check(text.equals(copy.text()) && text.equals(copy.customName()) && !copy.getUniqueId().equals(d.getUniqueId()),snap);
        var loc=new Location(world,12,70,25,90,15);
        var spawned=(TextDisplay)d.copy(loc);
        check(spawned.getLocation().equals(loc) && spawned.text().equals(text),spawned);
    }
    static void trades() {
        var a=(Villager)create(EntityType.VILLAGER);
        a.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).setBaseValue(44);
        a.setHealth(38);
        a.getEquipment().setHelmet(new ItemStack(Material.GOLDEN_HELMET));
        var r=new MerchantRecipe(new ItemStack(Material.APPLE,2),1,7,true,5,.25f);
        r.setDemand(3); r.setSpecialPrice(-1);
        r.addIngredient(new ItemStack(Material.EMERALD,4)); r.addIngredient(new ItemStack(Material.PAPER));
        a.setRecipes(List.of(r));
        a.setRecipe(0,r); a.increaseLevel(1);
        var b=(Villager)a.copy();
        check(b.getHealth()==38 && b.getMaxHealth()==44 && b.getEquipment().getHelmet().getType()==Material.GOLDEN_HELMET,"live fields");
        var trade=b.getRecipe(0);
        check(b.getVillagerLevel()==2 && trade.getIngredients().equals(r.getIngredients()) && trade.getDemand()==3
                && trade.getSpecialPrice()==-1 && trade.getUses()==1 && trade.getResult().equals(r.getResult()),b.getAsString());
        b.resetOffers(); check(b.getRecipes().isEmpty() && a.getRecipeCount()==1,"reset");
    }
    public static void main(String[] args) throws Exception {
        var server=MockBukkit.mock();
        try {
            var world=server.addSimpleWorld("overworld");
            int count=0;
            var failures=new ArrayList<EntityType>();
            for(var type:Registry.ENTITY_TYPE) {
                try { roundTrip(type); count++; }
                catch(Throwable ex) {
                    if(failures.size()<8) { System.err.println(type); ex.printStackTrace(); }
                    failures.add(type);
                }
            }
            System.out.println("Round trips: "+count+" getters: "+getters+" failures: "+failures);
            link(); batch(); fixtures(); snapshots(world); trades();
            check(failures.isEmpty(),failures);
            System.out.println("EntityNbtTest OK");
        } finally { MockBukkit.unmock(); }
    }
}
