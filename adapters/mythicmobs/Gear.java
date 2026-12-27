package io.lumine.mythic.core.volatilecode.v26_3;

import com.google.gson.Gson;
import io.lumine.mythic.api.adapters.AbstractLocation;
import io.lumine.mythic.api.volatilecode.handlers.VolatileItemHandler;
import io.lumine.mythic.core.skills.placeholders.PlaceholderMeta;
import io.lumine.mythic.core.utils.jnbt.CompoundTag;
import io.lumine.mythic.core.utils.jnbt.Tag;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import com.destroystokyo.paper.profile.*;
import static io.lumine.mythic.bukkit.BukkitAdapter.adapt;

public final class Gear implements VolatileItemHandler {
    private static final Gson JSON=new Gson();
    private final Map<String,PlayerProfile> skins=new ConcurrentHashMap<>();
    public void remember(Player player,String name) { skins.put(name,player.getPlayerProfile().clone()); }
    public ItemStack setSkinData(ItemStack item,String name,UUID id,String value,String signature) {
        if (!(item.getItemMeta() instanceof SkullMeta skull)) return item;
        var profile=name==null ? null : skins.get(name);
        if (profile==null || value!=null) {
            profile=Bukkit.createProfile(id==null ? UUID.randomUUID() : id,name);
            if (value!=null) profile.setProperty(new ProfileProperty("textures",value,signature));
        }
        skull.setPlayerProfile(profile);
        item.setItemMeta(skull);
        return item;
    }
    public ItemStack setDisplayName(ItemStack item,Component text) { item.editMeta(m -> m.displayName(text)); return item; }
    public ItemStack setLore(ItemStack item,Collection<Component> lore) {
        item.editMeta(m -> m.lore(lore==null ? null : List.copyOf(lore)));
        return item;
    }
    public void destroyItem(ItemStack item) { item.setAmount(0); }
    public float getItemRecharge(Player p) { return p.getAttackCooldown(); }
    public boolean getItemRecharging(Player p) { return getItemRecharge(p)<1; }
    public void resetItemRecharge(Player p) { p.resetCooldown(); }
    public void setTridentItem(Trident t,ItemStack item) { t.setItemStack(item); }
    public String serializeItem(ItemStack item) { return JSON.toJson(ItemData.json(item)); }
    public Map<String,Object> getComponentData(ItemStack item) {
        return item==null || item.isEmpty() ? Map.of() : ItemData.components(item.getItemMeta(),item.getType());
    }
    public String dumpComponentData(ItemStack item) { return JSON.toJson(getComponentData(item)); }
    public String dumpNBTData(ItemStack item) { return JSON.toJson(getComponentData(item).get("minecraft:custom_data")); }
    private static void component(ItemStack item,String name,Object data) {
        if (item==null || item.isEmpty()) return;
        var root=ItemData.save(item);
        @SuppressWarnings("unchecked") var patch=(Map<String,Object>)root.computeIfAbsent("components",k -> new LinkedHashMap<>());
        patch.put("minecraft:"+name,data);
        item.setItemMeta(ItemData.load(root).getItemMeta());
    }
    @SuppressWarnings("unchecked")
    public CompoundTag getNBTData(ItemStack item) {
        return VolatileCompoundTag.from((Map<String,Object>)getComponentData(item).getOrDefault("minecraft:custom_data",Map.of()));
    }
    public ItemStack setNBTData(ItemStack item,CompoundTag tags) { return setNBTData(item,tags,null); }
    public ItemStack setNBTData(ItemStack item,CompoundTag tags,PlaceholderMeta meta) {
        component(item,"custom_data",VolatileCompoundTag.raw(tags,meta));
        return item;
    }
    public ItemStack addNBTData(ItemStack item,String key,Tag value) {
        var tags=new LinkedHashMap<>(getNBTData(item).getValue());
        tags.put(key,value);
        return setNBTData(item,new VolatileCompoundTag(tags));
    }
    public Optional<String> getItemBlockStateValue(ItemStack item,String key) {
        Object data=getComponentData(item).get("minecraft:block_state");
        return data instanceof Map<?,?> m ? Optional.ofNullable((String)m.get(key)) : Optional.empty();
    }
    public void setItemBlockStateValue(ItemStack item,String key,String value) {
        Map<String,String> states=new HashMap<>();
        if (getComponentData(item).get("minecraft:block_state") instanceof Map<?,?> m)
            m.forEach((k,v) -> states.put(k.toString(),v.toString()));
        states.put(key,value);
        setItemBlockStateComponent(item,states);
    }
    public void setItemBlockStateComponent(ItemStack item,Map<String,String> states) { component(item,"block_state",states); }
    private ItemStack restrictions(ItemStack item,String name,Collection<Material> allowed) {
        component(item,name,List.of(Map.of("blocks",allowed.stream().map(m -> m.getKey().toString()).toList())));
        return item;
    }
    public ItemStack setCanPlaceOn(ItemStack item,Collection<Material> allowed) { return restrictions(item,"can_place_on",allowed); }
    public ItemStack setCanBreak(ItemStack item,Collection<Material> allowed) { return restrictions(item,"can_break",allowed); }
    private static Object number(String s,boolean integer) {
        if (s==null || s.isBlank()) return null;
        try {
            if (integer) return Integer.valueOf(s);
            float value=Float.parseFloat(s);
            return Float.isFinite(value)?value:null;
        } catch (NumberFormatException ignored) {
            var key=NamespacedKey.fromString(s);
            return key==null?null:key.toString();
        }
    }
    private void fuel(ItemStack item,String type,String field,String count,String speed) {
        var data=new LinkedHashMap<String,Object>();
        if (getComponentData(item).get("minecraft:"+type) instanceof Map<?,?> old) old.forEach((k,v) -> data.put(k.toString(),v));
        var units=number(count,true);
        var factor=number(speed,false);
        if (units!=null) data.put(field,units);
        if (factor!=null) data.put("speed_multiplier",factor);
        if (data.containsKey(field)) component(item,type,data);
    }
    public void setCompostableComponent(ItemStack item,String layers) { fuel(item,"compostable","layers",layers,null); }
    public void setCookingFuelComponent(ItemStack item,String time,String speed) { fuel(item,"cooking_fuel","burn_time",time,speed); }
    public void setBrewingFuelComponent(ItemStack item,String uses,String speed) { fuel(item,"brewing_fuel","uses",uses,speed); }

    public int spawnFakeItem(Player p,ItemStack item,AbstractLocation pos) {
        int id=Packets.nextId();
        Packets.bundle(p,List.of(Packets.add(id,UUID.randomUUID(),EntityType.ITEM,adapt(pos),0,0,null),
            new Packets.Meta(id).item(8,item).build()));
        return id;
    }
    public void collectFakeItem(Player p,int id) { Packets.bundle(p,List.of(MythicWire.collect(id,p.getEntityId(),1),Packets.remove(id))); }
    public void destroyFakeItem(Player p,int id) { Packets.send(p,Packets.remove(id)); }
}
