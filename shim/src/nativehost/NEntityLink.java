package nativehost;

import static nativehost.Convert.*;

import java.lang.ref.WeakReference;
import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.mockbukkit.mockbukkit.entity.*;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.inventory.EntityEquipmentMock;

/** A row belongs to one tick. Only the identity survives a refresh. */
class NEntityLink implements EntityMock.EntityLink {
    private static final Map<UUID, WeakReference<EntityMock>> cache = new WeakHashMap<>();
    private final EntityMock owner;
    private final String id;
    private List<Object> row;
    private int tick;
    private volatile boolean removed;
    private NData data;

    private static final Set<NEntityLink> dirty=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private int loadedTick=-1;
    private Map<String,Object> baseline;
    private volatile Map<String,Object> source;

    private Map<String,Object> fetch() {
        byte[] bytes=(byte[])request("nbt");
        if(bytes==null) throw new IllegalStateException("Missing NBT for "+id);
        try { return Nbt.decode(bytes,true); }
        catch(java.io.IOException ex) { throw new IllegalArgumentException("Invalid entity NBT",ex); }
    }

    /** Who shot it, as the server has it. */
    static void owner(org.bukkit.entity.Projectile shot) {
        Object id=((NEntityLink)((EntityMock)shot).entityLink).fetch().get("Owner");
        if(id!=null && org.bukkit.Bukkit.getEntity(EntityNbt.uuid(id)) instanceof org.bukkit.projectiles.ProjectileSource who) shot.setShooter(who);
    }

    private void merge(Map<String,Object> changes) {
        try { request("merge",Nbt.encode(changes,true)); }
        catch(java.io.IOException ex) { throw new IllegalArgumentException("Invalid entity patch",ex); }
    }

    public void touch(boolean write) {
        // Generated accessors hold the owner monitor through the actual mutation.
        if(removed) return;
        if(loadedTick!=Main.ticks) {
            flushOne();
            load(fetch());
        }
        if(write) dirty.add(this);
    }

    private void load(Map<String,Object> tags) {
        EntityNbt.read(owner,tags,true);
        baseline=EntityNbt.write(owner);
        source=tags;
        loadedTick=Main.ticks;
    }

    Map<String,Object> snapshot() {
        synchronized(owner) {
            touch(false);
            var original=source;
            if(original==null) source=original=fetch(); // a live setter invalidated the earlier snapshot
            var tags=new LinkedHashMap<>(original);
            var now=EntityNbt.write(owner);
            for(String key:baseline.keySet()) if(!now.containsKey(key)) tags.remove(key);
            tags.putAll(now);
            tags.put("id",owner.getType().getKey().asString());
            return tags;
        }
    }

    void restore(Map<String,Object> tags) {
        synchronized(owner) {
            merge(tags);
            dirty.remove(this);
            source=null;
            loadedTick=-1;
            tick=-1;
        }
    }

    private void flushOne() {
        synchronized(owner) {
            if(!dirty.remove(this) || removed) return;
            try {
                var now=EntityNbt.write(owner);
                var changes=new LinkedHashMap<>(now);
                changes.entrySet().removeIf(x->Nbt.equal(baseline.get(x.getKey()),x.getValue()));
                for(String key:baseline.keySet()) if(!now.containsKey(key)) {
                    // Vanilla merge cannot delete a tag. Use the empty/default value where possible.
                    switch(key) {
                        case "background" -> changes.put(key,0x40000000);
                        case "brightness","carriedBlockState","DisplayState","description" -> changes.put(key,Map.of());
                        case "DeathLootTable","LootTable" -> changes.put(key,"minecraft:empty");
                    }
                }
                if(!changes.isEmpty()) {
                    merge(changes);
                    var cached=source;
                    if(cached!=null) cached.putAll(changes);
                }
                baseline=now;
            } catch(RuntimeException ex) {
                dirty.add(this);
                throw ex;
            }
        }
    }

    static void flush() {
        if(dirty.isEmpty()) return;
        for(var link:dirty.toArray(NEntityLink[]::new)) link.flushOne();
    }

    static void before(String op) {
        switch(op) {
            case "w.summon","w.drop","w.explode","e.remove","e.tp","e.damage","e.sethealth","e.mount","e.unmount","e.eject","e.setinvisible","s.exec" -> flush();
        }
    }

    NEntityLink(NPlayer player) {
        owner=player;
        id=player.getUniqueId().toString();
        tick=-1;
    }

    NEntityLink(EntityMock owner, List<Object> row) {
        this.owner = owner;
        id = owner.getUniqueId().toString();
        update(row);
    }

    private void update(List<Object> r) {
        tick = Main.ticks;
        removed = r == null;
        if (!removed) row = r;
    }

    private List<Object> current() {
        if (tick != Main.ticks && !removed) update(list(request("info")));
        return row;
    }

    static Entity entity(Object value) {
        if (value == null) return null;
        var r = list(value);
        if ("player".equals(r.get(2))) return Host.server.player(r.getFirst());
        UUID uuid = UUID.fromString((String) r.getFirst());
        synchronized (cache) {
            var ref = cache.get(uuid);
            EntityMock e = ref == null ? null : ref.get();
            if (e != null && i(((NEntityLink)e.entityLink).row.get(1)) == i(r.get(1))) {
                ((NEntityLink)e.entityLink).update(r);
                return e;
            }
            EntityType type = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft((String)r.get(2)));
            if (type == null || type.getEntityClass() == null) return null;
            e = EntityMock.atLocation(place(r.subList(3,9)), () -> create(type, uuid));
            e.entityLink = new NEntityLink(e, r);
            cache.put(e.getUniqueId(), new WeakReference<>(e));
            return e;
        }
    }

    private static EntityMock create(EntityType type, UUID uuid) {
        if (type == EntityType.ITEM) return new ItemMock(Host.server,uuid,new ItemStack(Material.STONE)) {
            // An item that has just gone keeps the last one seen: plugins never expect null.
            private ItemStack last=new ItemStack(Material.STONE);
            @Override public ItemStack getItemStack() {
                ItemStack now=item((Object)entityLink.call("item"));
                if(now!=null) last=now;
                return now==null?last.clone():now;
            }
            @Override public void setItemStack(ItemStack stack) { entityLink.call("setitem",item(stack)); }
            @Override public int getPickupDelay() { return entityLink.number("delay").intValue(); }
            @Override public void setPickupDelay(int ticks) { entityLink.call("setdelay",ticks); }
        };
        var server=Host.server;
        if (type==EntityType.SHEEP) return new SheepMock(server,uuid) {
            public boolean isSheared() { return entityLink.call("mob","sheared"); }
            public void setSheared(boolean flag) { entityLink.call("setmob","sheared",flag); }
            public DyeColor getColor() { return DyeColor.valueOf(entityLink.<String>call("mob","color").toUpperCase(Locale.ROOT)); }
            public void setColor(DyeColor c) { entityLink.call("setmob","color",low(c)); }
        };
        if (type==EntityType.ZOMBIE) return new ZombieMock(server,uuid) {
            public boolean isBaby() { return entityLink==null ? super.isBaby() : entityLink.call("mob","baby"); }
            public void setBaby(boolean flag) { entityLink.call("setmob","baby",flag); }
            public boolean canBreakDoors() { return entityLink.call("mob","doors"); }
            public void setCanBreakDoors(boolean flag) { entityLink.call("setmob","doors",flag); }
        };
        if (type==EntityType.SLIME) return new SlimeMock(server,uuid) {
            public int getSize() { return entityLink==null ? super.getSize() : i(entityLink.call("mob","size")); }
            public void setSize(int size) { if(entityLink==null) super.setSize(size); else entityLink.call("setmob","size",size); }
        };
        if (type==EntityType.CREEPER) return new CreeperMock(server,uuid) {
            public boolean isPowered() { return entityLink.call("mob","powered"); }
            public void setPowered(boolean v) { entityLink.call("setmob","powered",v); }
            public boolean isIgnited() { return entityLink.call("mob","ignited"); }
            public void setIgnited(boolean v) { entityLink.call("setmob","ignited",v); }
            public void ignite() { setIgnited(true); }
            public int getFuseTicks() { return i(entityLink.call("mob","fuse")); }
            public void setFuseTicks(int v) { entityLink.call("setmob","fuse",v); }
            public int getExplosionRadius() { return i(entityLink.call("mob","radius")); }
            public void setExplosionRadius(int v) { entityLink.call("setmob","radius",v); }
        };
        return EntityTypesMock.createEntity(type.getEntityClass(),Host.server,uuid);
    }

    static List<Entity> entities(Object value) {
        List<Entity> results = new ArrayList<>();
        if (value != null) for (Object r : list(value)) {
            Entity e = entity(r);
            if (e != null) results.add(e);
        }
        return results;
    }

    Object request(String op, Object... args) {
        if(op.startsWith("set") || op.startsWith("add") || op.startsWith("del") || op.equals("tp")
                || op.equals("rotation") || op.equals("damage") || op.equals("heal") || op.equals("cleareffects")) source=null;
        Object[] a = new Object[args.length+1];
        a[0] = id;
        for (int j=0;j<args.length;j++) a[j+1] = args[j] instanceof Entity e ? e.getUniqueId().toString() : args[j];
        return Host.call("e."+op,a);
    }

    @SuppressWarnings("unchecked")
    public <T> T call(String op, Object... args) {
        Object result = switch (op) {
            case "location" -> place(current().subList(3,9));
            case "id" -> row.get(1);
            case "velocity" -> { var r=current(); yield new Vector(d(r.get(9)),d(r.get(10)),d(r.get(11))); }
            case "ground" -> current().get(12);
            case "dead" -> b(current().get(13)) || removed;
            case "valid" -> !removed && Boolean.TRUE.equals(request(op));
            case "remove" -> { request(op); removed=true; yield null; }
            case "tp" -> {
                Location to = (Location)args[0];
                if (to.getWorld()==null) { to=to.clone(); to.setWorld(owner.getWorld()); }
                update(list(request(op,place(to))));
                yield !removed && owner.getWorld()==to.getWorld() && owner.getLocation().distanceSquared(to)<1e-10;
            }
            case "rotation" -> { request(op,args); tick=-1; yield null; }
            case "setvel" -> { Vector v=(Vector)args[0]; request(op,v.getX(),v.getY(),v.getZ()); tick=-1; yield null; }
            case "custom","name" -> { Object v=request(op); yield v==null ? null : text(v); }
            case "setcustom" -> request(op,args[0]==null ? null : json((net.kyori.adventure.text.Component)args[0]));
            case "tags" -> request(op) instanceof List<?> l ? new HashSet<>(l) : null;
            case "vehicle","target" -> entity(request(op));
            case "passengers","near" -> entities(request(op,args));
            case "box" -> {
                var q=list(request(op));
                yield new BoundingBox(d(q.get(0)),d(q.get(1)),d(q.get(2)),d(q.get(3)),d(q.get(4)),d(q.get(5)));
            }
            case "equipment" -> new Gear((LivingEntityMock)owner);
            case "attribute" -> new Stat((Attribute)args[0]);
            case "pathfinder" -> new NPathfinder((Mob)owner,this);
            case "pdc" -> { if(data==null) data=new NData(this); yield data; }
            case "effects" -> {
                List<PotionEffect> effects=new ArrayList<>();
                for (Object v:list(request(op))) {
                    var r=list(v);
                    var t=Registry.MOB_EFFECT.get(NamespacedKey.minecraft((String)r.getFirst()));
                    if(t!=null) effects.add(new PotionEffect(t,i(r.get(1)),i(r.get(2)),b(r.get(3)),b(r.get(4)),b(r.get(5))));
                }
                yield effects;
            }
            case "addeffect" -> {
                PotionEffect p=(PotionEffect)args[0];
                yield request(op,p.getType().getKey().toString(),p.getDuration(),p.getAmplifier(),p.isAmbient(),p.hasParticles(),p.hasIcon());
            }
            case "damage","heal","sethealth" -> { tick=-1; yield request(op,args); }
            default -> request(op,args);
        };
        return (T)result;
    }

    private final class Stat extends AttributeInstanceMock {
        final String key;
        Stat(Attribute a) { super(a,0); key=a.getKey().toString(); }
        @Override public double getBaseValue() { return d(request("base",key)); }
        @Override public double getValue() { return d(request("value",key)); }
        @Override public void setBaseValue(double v) { request("setbase",key,v); }
        @Override public Collection<AttributeModifier> getModifiers() {
            List<AttributeModifier> out=new ArrayList<>();
            for(Object v:list(request("mods",key))) {
                var a=list(v);
                var k=NamespacedKey.fromString((String)a.get(0));
                if(k!=null) out.add(new AttributeModifier(k,d(a.get(1)),AttributeModifier.Operation.values()[i(a.get(2))]));
            }
            return out;
        }
        @Override public AttributeModifier getModifier(net.kyori.adventure.key.Key k) { return getModifiers().stream().filter(m->m.getKey().equals(k)).findFirst().orElse(null); }
        @Override public AttributeModifier getModifier(UUID u) { return getModifiers().stream().filter(m->m.getUniqueId().equals(u)).findFirst().orElse(null); }
        @Override public void removeModifier(UUID u) { var m=getModifier(u); if(m!=null) removeModifier(m); }
        @Override public void removeModifier(net.kyori.adventure.key.Key k) { request("delmod",key,k.asString()); }
        @Override public void removeModifier(AttributeModifier m) { removeModifier(m.getKey()); }
        @Override public void addModifier(AttributeModifier m) { request("addmod",key,m.getKey().toString(),m.getAmount(),m.getOperation().ordinal()); }
        @Override public void addTransientModifier(AttributeModifier m) { addModifier(m); }
    }

    private final class Gear extends EntityEquipmentMock {
        Gear(LivingEntityMock holder) { super(holder); }
        @Override public ItemStack getItem(EquipmentSlot slot) {
            ItemStack s=item(request("equipment",slot.name()));
            return s==null ? new ItemStack(Material.AIR) : s;
        }
        @Override public void setItem(EquipmentSlot slot, ItemStack s, boolean silent) { request("setequipment",slot.name(),item(s)); }
        @Override public ItemStack getItemInMainHand() { return getItem(EquipmentSlot.HAND); }
        @Override public void setItemInMainHand(ItemStack s, boolean silent) { setItem(EquipmentSlot.HAND,s,silent); }
        @Override public ItemStack getItemInOffHand() { return getItem(EquipmentSlot.OFF_HAND); }
        @Override public void setItemInOffHand(ItemStack s, boolean silent) { setItem(EquipmentSlot.OFF_HAND,s,silent); }
        @Override public ItemStack getHelmet() { return getItem(EquipmentSlot.HEAD); }
        @Override public void setHelmet(ItemStack s, boolean silent) { setItem(EquipmentSlot.HEAD,s,silent); }
        @Override public ItemStack getChestplate() { return getItem(EquipmentSlot.CHEST); }
        @Override public void setChestplate(ItemStack s, boolean silent) { setItem(EquipmentSlot.CHEST,s,silent); }
        @Override public ItemStack getLeggings() { return getItem(EquipmentSlot.LEGS); }
        @Override public void setLeggings(ItemStack s, boolean silent) { setItem(EquipmentSlot.LEGS,s,silent); }
        @Override public ItemStack getBoots() { return getItem(EquipmentSlot.FEET); }
        @Override public void setBoots(ItemStack s, boolean silent) { setItem(EquipmentSlot.FEET,s,silent); }
    }
}
