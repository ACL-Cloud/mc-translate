package com.nisovin.shopkeepers.compat.v26_4_R1;

import com.nisovin.shopkeepers.SKShopkeepersPlugin;
import com.nisovin.shopkeepers.compat.CompatProvider;
import com.nisovin.shopkeepers.libs.blacommons.data.container.DataContainer;
import com.nisovin.shopkeepers.util.inventory.ItemStackComponentsData;
import com.nisovin.shopkeepers.util.inventory.ItemStackMetaTag;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.world.WeatheringCopperState;
import java.util.*;
import org.mockbukkit.mockbukkit.inventory.data.ItemData;
import org.mockbukkit.mockbukkit.inventory.data.Snbt;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import io.papermc.paper.event.entity.ItemTransportingEntityValidateTargetEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.view.builder.InventoryViewBuilder;
import org.bukkit.profile.PlayerProfile;

public class CompatProviderImpl implements CompatProvider, Listener {
    public static final String VERSION_ID = "26_4_R1";
    private static final LegacyComponentSerializer TEXT = LegacyComponentSerializer.legacySection();
    private SKShopkeepersPlugin plugin;

    public String getVersionId() { return VERSION_ID; }
    public void onEnable() {
        plugin = SKShopkeepersPlugin.getPlugin(SKShopkeepersPlugin.class);
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }
    public void onDisable() { HandlerList.unregisterAll(this); }
    @EventHandler(ignoreCancelled=true)
    public void protect(ItemTransportingEntityValidateTargetEvent e) {
        if (e.getBlock()!=null && plugin.getProtectedContainers().isProtectedContainer(e.getBlock())) e.setAllowed(false);
    }
    public void overwriteLivingEntityAI(LivingEntity entity) {
        entity.setAI(false);
        entity.setCollidable(false);
    }
    public boolean supportsCustomMobAI() { return false; }
    public boolean isNoAIDisablingGravity() { return false; }
    public void tickAI(LivingEntity entity,int ticks) {
        if (!entity.isValid()) return;
        Location eye = entity.getEyeLocation();
        Player nearest = null;
        double distance = 64;
        for (Player p : entity.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(eye);
            if (d<distance && p.getGameMode()!=GameMode.SPECTATOR) { nearest=p; distance=d; }
        }
        if (nearest!=null && distance>0) {
            eye.setDirection(nearest.getEyeLocation().toVector().subtract(eye.toVector()));
            entity.setRotation(eye.getYaw(),eye.getPitch());
        }
    }
    public void setOnGround(Entity e,boolean ground) {
        if (ground && e.getVelocity().getY()<0) e.setVelocity(e.getVelocity().setY(0));
    }
    public void setNoclip(Entity e) {
        if (e instanceof LivingEntity living) living.setCollidable(false);
        e.setGravity(false);
    }
    public void setInventoryViewTitle(InventoryViewBuilder<?> builder,String title) { builder.title(TEXT.deserialize(title)); }
    public void updateTrades(Player p) {
        if (p.getOpenInventory().getTopInventory() instanceof MerchantInventory inv) {
            Merchant merchant = inv.getMerchant();
            merchant.setRecipes(new ArrayList<>(merchant.getRecipes()));
        }
        p.updateInventory();
    }
    public boolean matches(ItemStack provided,ItemStack required) {
        if (required==null || required.isEmpty()) return provided==null || provided.isEmpty();
        if (provided==null || provided.isEmpty() || provided.getType()!=required.getType()) return false;
        return provided.isSimilar(required) || matches(getItemStackMetaTag(provided),getItemStackMetaTag(required),false);
    }
    public ItemStackMetaTag getItemStackMetaTag(ItemStack item) {
        return new ItemStackMetaTag(item==null || item.isEmpty() ? null : ItemData.save(item).get("components"));
    }
    public boolean matches(ItemStackMetaTag provided,ItemStackMetaTag required,boolean partial) {
        return subset(provided.getNmsTag(),required.getNmsTag(),partial);
    }
    private static boolean subset(Object actual,Object wanted,boolean partial) {
        if (wanted==null || Objects.deepEquals(actual,wanted)) return true;
        if (wanted instanceof Map<?,?> m && actual instanceof Map<?,?> a)
            return m.entrySet().stream().allMatch(e -> a.containsKey(e.getKey()) && subset(a.get(e.getKey()),e.getValue(),partial));
        if (partial && wanted instanceof List<?> list && actual instanceof List<?> a)
            return list.isEmpty() ? a.isEmpty() : list.stream().allMatch(x -> a.stream().anyMatch(y -> subset(y,x,true)));
        return false;
    }
    public ItemStackComponentsData getItemStackComponentsData(ItemStack item) {
        if (item==null || item.isEmpty()) return null;
        var patch = ItemData.components(item.getItemMeta(),item.getType());
        if (patch.isEmpty()) return null;
        var data = DataContainer.create();
        patch.forEach((key,value) -> data.set(key,Snbt.format(value)));
        return ItemStackComponentsData.ofNonNull(data);
    }
    public ItemStack deserializeItemStack(int version,NamespacedKey id,int count,ItemStackComponentsData data) {
        Map<String,Object> patch = new LinkedHashMap<>();
        if (data!=null) data.getValues().forEach((key,value) -> patch.put(key,Snbt.parse(value.toString())));
        return ItemData.load(Map.of("id",id.toString(),"count",count,"components",patch));
    }
    public void setCopperGolemWeatherState(Golem g,String state) {
        if (g instanceof CopperGolem copper) copper.setWeatheringState(WeatheringCopperState.valueOf(state.toUpperCase(Locale.ROOT)));
    }
    public void setCopperGolemNextWeatheringTick(Golem g,int tick) {
        if (g instanceof CopperGolem copper) copper.setOxidizing(tick<0 ? CopperGolem.Oxidizing.waxed() : CopperGolem.Oxidizing.atTime(tick));
    }
    public void setMannequinHideDescription(LivingEntity e,boolean hide) {
        if (e instanceof Mannequin m) m.setDescription(hide ? null : Mannequin.defaultDescription());
    }
    public void setMannequinDescription(LivingEntity e,String description) {
        if (e instanceof Mannequin m) m.setDescription(description==null ? null : TEXT.deserialize(description));
    }
    public void setMannequinMainHand(LivingEntity e,MainHand hand) { if (e instanceof Mannequin m) m.setMainHand(hand); }
    public void setMannequinPose(LivingEntity e,Pose pose) { e.setPose(pose,true); }
    public void setMannequinProfile(LivingEntity e,PlayerProfile profile) {
        if (!(e instanceof Mannequin m)) return;
        if (profile==null) m.setProfile(Mannequin.defaultProfile());
        else {
            var p = profile instanceof com.destroystokyo.paper.profile.PlayerProfile paper ? paper : Bukkit.createProfile(profile.getUniqueId(),profile.getName());
            m.setProfile(ResolvableProfile.resolvableProfile(p));
        }
    }
    public void setZombieNautilusVariant(LivingEntity e,NamespacedKey key) {
        if (e instanceof ZombieNautilus n) {
            var variant = Bukkit.getRegistry(ZombieNautilus.Variant.class).get(key);
            if (variant!=null) n.setVariant(variant);
        }
    }
    public NamespacedKey cycleZombieNautilusVariant(NamespacedKey key,boolean backwards) {
        var variants = Bukkit.getRegistry(ZombieNautilus.Variant.class).stream().map(Keyed::getKey).toList();
        return variants.isEmpty() ? key : variants.get(Math.floorMod(variants.indexOf(key)+(backwards ? -1 : 1),variants.size()));
    }
    public void setSulfurCubeSize(LivingEntity e,int size) { if (e instanceof SulfurCube cube) cube.setSize(size); }
}
