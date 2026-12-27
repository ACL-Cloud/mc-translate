package me.libraryaddict.disguise.utilities.reflection.v26_R3;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.ProfileLookupCallback;
import net.minecraft.world.item.component.ResolvableProfile;
import io.netty.buffer.ByteBuf;
import java.util.*;
import me.libraryaddict.disguise.utilities.DisguiseValues;
import me.libraryaddict.disguise.utilities.reflection.ReflectionManagerAbstract;
import nativehost.Blocks;
import nativehost.Packets;
import net.minecraft.server.MinecraftServer;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import org.mockbukkit.mockbukkit.entity.SimpleEntityMock;
import org.mockbukkit.mockbukkit.inventory.meta.ItemMetaMock;

public final class ReflectionManager extends ReflectionManagerAbstract {
    private final Map<Player,Integer> states = Collections.synchronizedMap(new WeakHashMap<>());
    private final Set<Player> self = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    @Override public Object getMinecraftServer() { return MinecraftServer.getServer(); }
    @Override public Object getWorldServer(World world) { return world; }
    @Override public Object getNmsEntity(Entity entity) { return entity; }
    @Override public Entity getBukkitEntity(Object entity) { return (Entity) entity; }
    @Override public Object getPlayerConnectionOrPlayer(Player player) { return player; }
    @Override public Object getPlayerFromPlayerConnection(Object connection) { return connection; }
    @Override public double getPing(Player player) { return player.getPing(); }
    @Override public boolean hasInvul(Entity entity) {
        return entity.isInvulnerable() || entity instanceof LivingEntity living && living.getNoDamageTicks() > 0;
    }
    @Override public int getIncrementedStateId(Player player) { return states.merge(player, 1, (n, one) -> (n + one) & 32767); }
    @Override public int getNewEntityId() { return Packets.nextId(); }
    @Override public int getNewEntityId(boolean increment) { return increment ? getNewEntityId() : Packets.peekId(); }
    @Override public Object getEntityType(EntityType type) { return type; }
    @Override public Object getEntityType(NamespacedKey key) { return Registry.ENTITY_TYPE.get(key); }
    @Override public Object registerEntityType(NamespacedKey key) { return getEntityType(key); }
    @Override public int getEntityTypeId(EntityType type) { return type == null || type == EntityType.UNKNOWN ? -1 : Packets.type(type); }
    @Override public int getEntityTypeId(Object type) { return getEntityTypeId((EntityType) type); }
    @Override public Object createMinecraftKey(String key) { return NamespacedKey.fromString(key); }

    @Override public Object createEntityInstance(String name) {
        var key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : createEntityInstance((EntityType) getEntityType(key), name);
    }

    @Override public Object createEntityInstance(EntityType type, String name) {
        if (type == null || type == EntityType.UNKNOWN) return null;
        // Detached prototypes must not query the world's spawn over RPC.
        return EntityMock.atLocation(new Location(null, 0, 0, 0), () -> new SimpleEntityMock((ServerMock) Bukkit.getServer()) {
            @Override public EntityType getType() { return type; }
        });
    }

    @Override public DisguiseValues constructValues(Object entity) {
        EntityType type = getBukkitEntity(entity).getType();
        return Body.of(type).values(switch (type) {
            case PLAYER, ARMOR_STAND -> 0;
            case VILLAGER, WANDERING_TRADER -> 100;
            case BAT -> 80;
            case GHAST -> 10;
            default -> type.isAlive() && type.getEntityClass() != null && !Animals.class.isAssignableFrom(type.getEntityClass()) ? 80 : 120;
        });
    }

    @Override public Float getSoundModifier(Object entity) {
        return switch (getBukkitEntity(entity).getType()) {
            case COW, MOOSHROOM, PIG, SHEEP, CHICKEN, RABBIT, PARROT, WOLF, GOAT -> 0.4f;
            case BAT, SILVERFISH, ENDERMITE -> 0.1f;
            case GHAST, ENDER_DRAGON -> 5f;
            default -> 1f;
        };
    }

    @Override public ByteBuf getDataWatcherValues(Object entity) {
        return Metadata.encode(getBukkitEntity(entity));
    }

    private static final List<Class<? extends Keyed>> VARIANTS = List.of(Art.class, Cat.Type.class,
        Frog.Variant.class, Wolf.Variant.class, Cow.Variant.class, Chicken.Variant.class, Pig.Variant.class);

    private static List<? extends Keyed> variants(Class<? extends Keyed> kind) {
        // RegistryMock iteration is unordered. These registries use key order in 779.
        return Bukkit.getRegistry(kind).stream().sorted(Comparator.comparing(v -> v.getKey().toString())).toList();
    }

    @Override public <T> int getIntFromType(T value) {
        for (var kind : VARIANTS) if (kind.isInstance(value)) return variants(kind).indexOf(value);
        return super.getIntFromType(value);
    }

    @Override public <T> T getTypeFromInt(Class<T> kind, int id) {
        if (VARIANTS.contains(kind)) return kind.cast(variants(kind.asSubclass(Keyed.class)).get(id));
        return super.getTypeFromInt(kind, id);
    }

    @Override public Material getMaterial(String name) { return Material.matchMaterial(name); }
    @Override public String getItemName(Material material) { return material.getKey().toString(); }
    @Override public ItemStack getBukkitItem(Object item) {
        return item instanceof net.minecraft.world.item.ItemStack stack ? stack.bukkit() : (ItemStack) item;
    }
    @Override public ItemStack getCraftItem(ItemStack item) { return item.clone(); }
    @Override public ItemMeta getDeserializedItemMeta(Map<String,Object> fields) { return ItemMetaMock.deserialize(fields); }
    @Override public int getCombinedIdByBlockData(BlockData data) { return Blocks.id(data.getAsString()); }
    @Override public int getCombinedIdByItemStack(ItemStack stack) {
        var block = Blocks.of(stack.getType().getKey().getKey());
        return block == null ? 0 : block.normal;
    }
    @Override public BlockData getBlockDataByCombinedId(int id) { return Bukkit.createBlockData(Blocks.text(id)); }
    @Override public ItemStack getItemStackByCombinedId(int id) {
        Material material = getBlockDataByCombinedId(id).getMaterial();
        return new ItemStack(material.isItem() ? material : Material.AIR);
    }

    @Override public GameProfile getProfile(Player player) { return profile(player); }
    private static GameProfile profile(OfflinePlayer player) {
        return ResolvableProfile.of(player.getPlayerProfile()).gameProfile();
    }

    @Override public Object getMinecraftSessionService() { return this; }
    public GameProfile fillProfileProperties(GameProfile input, boolean signed) {
        Player online = Bukkit.getPlayer(input.id());
        OfflinePlayer known = online == null ? Bukkit.getOfflinePlayerIfCached(input.name()) : online;
        if (known != null && known.getName() != null && input.id().equals(known.getUniqueId())) return profile(known);
        try {
            var account = nativehost.Accounts.of(input.id());
            if (account == null) return input;
            var filled = new GameProfile(account.id(), account.name());
            for (var p : account.properties()) filled.properties().put(p.getName(), new com.mojang.authlib.properties.Property(p.getName(), p.getValue(), p.getSignature()));
            return filled;
        } catch (java.io.IOException e) { return input; }
    }

    @Override public void injectCallback(String name, ProfileLookupCallback callback) {
        OfflinePlayer p = Bukkit.getPlayerExact(name);
        if (p == null) p = Bukkit.getOfflinePlayerIfCached(name);
        if (p != null) { callback.onProfileLookupSucceeded(name, p.getUniqueId()); return; }
        try {
            var account = nativehost.Accounts.named(name);
            if (account == null) throw new NoSuchElementException(name);
            callback.onProfileLookupSucceeded(account.name(), account.id());
        } catch (java.io.IOException | NoSuchElementException e) { callback.onProfileLookupFailed(name, e); }
    }

    @Override public void setBoundingBox(Entity e, double x, double y, double z) {
        // Physics is owned by Pumpkin. Client dimensions follow the spawn type and age.
    }

    // A refresh spans two ticks. Keep its viewer list local, but retain self-view across refreshes.
    private final class Tracker extends HashSet<Player> {
        final Entity target;

        Tracker(Entity entity) {
            target = entity;
            addAll(entity.getTrackedBy());
            if (entity instanceof Player p && self.contains(p)) super.add(p);
        }

        @Override public boolean add(Player viewer) {
            if (target == viewer) self.add(viewer);
            return super.add(viewer);
        }

        @Override public boolean remove(Object viewer) {
            if (target == viewer) self.remove(viewer);
            return super.remove(viewer);
        }
    }

    @Override public Object getEntityTracker(Entity entity) { return new Tracker(entity); }
    @Override public Object getTrackerEntryFromTracker(Object tracker) { return tracker; }
    @Override public Set<Player> getTrackedEntities(Object tracker) { return (Tracker) tracker; }

    @Override public void clearEntityTracker(Object tracker, Object viewer) {
        // LibsDisguises sends destroy itself. Keep Bukkit visibility intact for the delayed respawn.
        getTrackedEntities(tracker).remove(viewer);
    }

    @Override public void addEntityTracker(Object tracker, Object viewer) {
        Tracker tracking = (Tracker) tracker;
        Entity target = tracking.target;
        Player player = (Player) viewer;
        if (target == player || !target.isValid() || !player.isOnline() || !target.getTrackedBy().contains(player)) return;
        Metadata.respawn(target, player);
        tracking.add(player);
    }

    @Override public void setImpulse(Entity entity) {
        byte[] velocity = Packets.velocity(entity.getEntityId(), entity.getVelocity());
        for (Player viewer : entity.getTrackedBy()) Packets.send(viewer, velocity);
    }
}
