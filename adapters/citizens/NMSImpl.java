package net.citizensnpcs.nms.v26_4_R1.util;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import java.util.*;
import java.util.function.Consumer;
import nativehost.Packets;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.ai.NavigatorParameters;
import net.citizensnpcs.api.ai.event.CancelReason;
import net.citizensnpcs.api.command.CommandManager;
import net.citizensnpcs.api.event.*;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.api.npc.BlockBreaker;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.EntityMock;
import net.citizensnpcs.Settings.Setting;
import net.citizensnpcs.trait.CommandTrait;
import net.citizensnpcs.trait.DisguiseTrait;
import net.citizensnpcs.trait.ScoreboardTrait;
import net.citizensnpcs.api.util.BoundingBox;
import net.citizensnpcs.api.util.EntityDim;
import net.citizensnpcs.api.util.SpigotUtil.InventoryViewAPI;
import net.citizensnpcs.npc.*;
import net.citizensnpcs.npc.ai.*;
import net.citizensnpcs.npc.skin.profile.ProfileFetcher;
import net.citizensnpcs.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

public final class NMSImpl implements NMSBridge, Listener {
    private static final Map<Integer,NPC> active = new java.util.concurrent.ConcurrentHashMap<>();
    /** A creature of the server that stands for an NPC. */
    public static NPCHolder view(Object o) {
        if (o instanceof NPCHolder h) return h;
        NPC npc = o instanceof Entity e ? active.get(e.getEntityId()) : null;
        return npc == null ? null : () -> npc;
    }
    private final Map<Entity,Location> goals = new WeakHashMap<>();

    public void load(CommandManager commands) {
        Bukkit.getPluginManager().registerEvents(this, CitizensAPI.getPlugin());
        Bukkit.getOnlinePlayers().forEach(this::listen);
        for (EntityType type : EntityType.values())
            if (type.isSpawnable()) EntityControllers.put(type, () -> new MobController(type));
        EntityControllers.put(EntityType.PLAYER, HumanController::new);
    }

    @EventHandler public void join(PlayerJoinEvent event) { listen(event.getPlayer()); }

    // Citizens resolves clicks through NPCHolder, while the actual mob stays linked to Pumpkin.
    private static final class ClickTarget extends EntityMock implements NPCHolder {
        private final NPC npc;
        ClickTarget(NPC npc, Entity e) {
            super((ServerMock) Bukkit.getServer(), e.getUniqueId());
            this.npc = npc;
            setLocation(e.getLocation());
        }
        public NPC getNPC() { return npc; }
        public EntityType getType() { return npc == null ? EntityType.UNKNOWN : npc.getEntity().getType(); }
        public int getEntityId() { return npc.getEntity().getEntityId(); }
    }

    private void listen(Player player) {
        Packets.clicks(player, "citizens", (id, left) ->
            Bukkit.getScheduler().runTask(CitizensAPI.getPlugin(), () -> {
                NPC npc = active.get(id);
                if (npc == null || !player.isOnline() || !npc.isSpawned() || npc.isHiddenFrom(player)) return;
                Entity e = npc.getEntity();
                if (e.getEntityId() != id || e.getWorld() != player.getWorld()
                    || player.getLocation().distanceSquared(e.getLocation()) > 36
                    || e instanceof Human h && !h.viewers.contains(player)) return;
                if (left) {
                    var click = new NPCLeftClickEvent(npc, player);
                    Bukkit.getPluginManager().callEvent(click);
                    if (click.isCancelled()) return;
                    CommandTrait commands = npc.getTraitNullable(CommandTrait.class);
                    if (commands != null) commands.dispatch(player, CommandTrait.Hand.LEFT);
                    if (!npc.isProtected() && e instanceof Human h && h.isValid()) h.hit(player);
                } else {
                    Entity target = e instanceof Human ? e : new ClickTarget(npc, e);
                    Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(player, target, EquipmentSlot.HAND));
                }
            }));
    }

    public static class MobController extends AbstractEntityController {
        private final EntityType type;
        MobController(EntityType type) { this.type = type; }

        protected Entity createEntity(Location at, NPC npc) {
            // The NPC still says its former type while it changes.
            Entity e = ((nativehost.NWorld) at.getWorld()).summon(at, npc.hasTrait(DisguiseTrait.class) ? npc.getCosmeticEntityType() : type, npc.getUniqueId());
            if (Setting.USE_SCOREBOARD_TEAMS.asBoolean()) npc.getOrAddTrait(ScoreboardTrait.class).createTeam(e.getUniqueId().toString());
            if (e instanceof LivingEntity living) living.setAI(false);
            return e;
        }

        public void create(Location at, NPC npc) {
            super.create(at, npc);
            Entity e = getBukkitEntity();
            active.put(e.getEntityId(), npc);
            if (!(e instanceof Human)) {
                configure(npc, e);
                Bukkit.getScheduler().runTaskTimer(CitizensAPI.getPlugin(), task -> {
                    if (getBukkitEntity() != e || !e.isValid()) {
                        if (getBukkitEntity() == e) npc.despawn(e.isDead() ? DespawnReason.DEATH : DespawnReason.PENDING_RESPAWN);
                        task.cancel();
                        return;
                    }
                    ((CitizensNPC) npc).update();
                    if (getBukkitEntity() == e) configure(npc, e);
                }, 1, 1);
            }
        }

        private void configure(NPC npc, Entity e) {
            if (e.isInvulnerable() != npc.isProtected()) e.setInvulnerable(npc.isProtected());
            if (e instanceof LivingEntity l) l.setCollidable(!npc.data().get(NPC.Metadata.NO_PHYSICS, false)
                && npc.data().get(NPC.Metadata.COLLIDABLE, false));
        }

        private void detach() {
            Entity e = getBukkitEntity();
            if (e != null) active.remove(e.getEntityId());
            if (e instanceof Human h) h.remove();
        }
        public void die() { detach(); super.die(); }
        public void remove() { detach(); super.remove(); }
    }

    public static final class HumanController extends MobController {
        HumanController() { super(EntityType.PLAYER); }
        protected Entity createEntity(Location at, NPC npc) {
            String name = npc.requiresNameHologram() ? Util.getTeamName(npc.getMinecraftUniqueId()) : npc.getFullName();
            if (name.length() > 16) name = name.substring(0, 16);
            if (Setting.USE_SCOREBOARD_TEAMS.asBoolean()) npc.getOrAddTrait(ScoreboardTrait.class).createTeam(name);
            return new Human(npc, at, name);
        }
    }

    public void addEntityToWorld(Entity e, SpawnReason reason, Consumer<Boolean> done) {
        if (e instanceof Human h) h.getSkinTracker().getSkin().apply(h);
        done.accept(e.isValid());
    }

    public Runnable playerTicker(NPC npc, Player player) {
        return () -> {
            if (npc.getEntity() != player) return;
            ((CitizensNPC) npc).update();
            if (player.isValid()) ((Human) player).run();
        };
    }

    public void remove(Entity e) { e.remove(); }
    public void removeFromWorld(Entity e) { e.remove(); }
    public boolean isValid(Entity e) { return e.isValid(); }
    public void shutdown() {
        for (NPC npc : List.copyOf(active.values())) if (npc.getEntity() instanceof Human h) h.remove();
        active.clear();
        for (Player p : Bukkit.getOnlinePlayers()) Packets.clicks(p, "citizens", null);
    }

    public void look(Entity e, Entity target) {
        look(e, target instanceof LivingEntity l ? l.getEyeLocation() : target.getLocation(), false, false);
    }
    public void look(Entity e, Location target, boolean immediate, boolean headOnly) {
        Location from = e instanceof LivingEntity l ? l.getEyeLocation() : e.getLocation();
        Vector delta = target.toVector().subtract(from.toVector());
        if (delta.lengthSquared() == 0) return;
        from.setDirection(delta);
        if (headOnly) setHeadYaw(e, from.getYaw());
        else look(e, from.getYaw(), from.getPitch());
    }
    public void look(Entity e, float yaw, float pitch) { e.setRotation(yaw, pitch); setHeadYaw(e, yaw); }
    public float getYaw(Entity e) { return e.getLocation().getYaw(); }
    public float getHeadYaw(Entity e) { return e instanceof Human h ? h.head : getYaw(e); }
    public void setBodyYaw(Entity e, float yaw) { e.setRotation(yaw, e.getLocation().getPitch()); }
    public void setHeadAndBodyYaw(Entity e, float yaw) { look(e, yaw, e.getLocation().getPitch()); }
    public void setPitch(Entity e, float pitch) { e.setRotation(getYaw(e), pitch); }
    public void setHeadYaw(Entity e, float yaw) {
        if (e instanceof Human h) h.head = yaw;
        else if (getYaw(e) != yaw) setBodyYaw(e, yaw);
    }
    public void setLocationDirectly(Entity e, Location at) {
        if (e instanceof Human h) { h.setLocation(at); h.head = at.getYaw(); }
        else if (!at.equals(e.getLocation())) e.teleport(at);
    }

    private record Route(AStarNavigationStrategy path) implements MCNavigationStrategy.MCNavigator {
        public CancelReason getCancelReason() { return path.getCancelReason(); }
        public Iterable<Vector> getPath() { return path.getPath(); }
        public void stop() { path.stop(); }
        public boolean update() { return path.update(); }
    }

    public Route getTargetNavigator(Entity e, Location to, NavigatorParameters params) {
        return new Route(new AStarNavigationStrategy(active.get(e.getEntityId()), to, params));
    }
    public Route getTargetNavigator(Entity e, Iterable<Vector> path, NavigatorParameters params) {
        return new Route(new AStarNavigationStrategy(active.get(e.getEntityId()), path, params));
    }
    public MCTargetStrategy.TargetNavigator getTargetNavigator(Entity e, Entity target, NavigatorParameters params) {
        return new MCTargetStrategy.TargetNavigator() {
            Route route;
            public Location getCurrentDestination() { return target.getLocation(); }
            public Iterable<Vector> getPath() { return route == null ? List.of() : route.getPath(); }
            public void setPath() { stop(); route = getTargetNavigator(e, target.getLocation(), params); }
            public void stop() { if (route != null) route.stop(); route = null; }
            public void update() { if (route != null && route.update()) stop(); }
        };
    }
    public boolean canNavigateTo(Entity e, Location at, NavigatorParameters params) {
        return e.getWorld() == at.getWorld() && at.getBlock().isPassable();
    }
    public Location getDestination(Entity e) { return goals.get(e); }
    public void cancelMoveDestination(Entity e) { goals.remove(e); }
    public void setNavigationTarget(Entity e, Entity target, float speed) {
        Location at = target.getLocation();
        setDestination(e, at.getX(), at.getY(), at.getZ(), speed);
    }
    public void setDestination(Entity e, double x, double y, double z, float speed) {
        Location at = e.getLocation(), goal = new Location(at.getWorld(), x, y, z);
        goals.put(e, goal);
        Vector d = goal.toVector().subtract(at.toVector());
        double length = d.length();
        if (length < 1e-5 || speed <= 0) return;
        double step = Math.min(1, .2 * speed / length);
        if (d.getX() != 0 || d.getZ() != 0) at.setDirection(d.clone().setY(0));
        at.add(d.multiply(step));
        setLocationDirectly(e, at);
        setHeadYaw(e, at.getYaw());
    }
    public float getMovementSpeed(Entity e) { return .2f; }
    public void setNoGravity(Entity e, boolean value) { if (e.hasGravity() == value) e.setGravity(!value); }
    public void setVerticalMovement(Entity e, double value) { e.setVelocity(e.getVelocity().setY(value)); }
    public void setShouldJump(Entity e) { setVerticalMovement(e, .42); }
    public boolean shouldJump(Entity e) { return e.getVelocity().getY() > 0; }
    public boolean isOnGround(Entity e) { return e.isOnGround(); }
    public boolean isSolid(Block b) { return b.getType().isSolid(); }
    public float getStepHeight(Entity e) { return 1; }
    public float getForwardBackwardMovement(Entity e) { return (float)e.getVelocity().getZ(); }
    public float getXZMovement(Entity e) { return (float)e.getVelocity().getX(); }
    public void trySwim(Entity e) { trySwim(e, .04f); }
    public void trySwim(Entity e, float amount) { if (e.isInWater()) setVerticalMovement(e, amount); }
    public double getWidth(Entity e) { return e.getWidth(); }
    private static BoundingBox box(org.bukkit.util.BoundingBox b) {
        return new BoundingBox(b.getMinX(), b.getMinY(), b.getMinZ(), b.getMaxX(), b.getMaxY(), b.getMaxZ());
    }
    public BoundingBox getBoundingBox(Entity e) { return box(e.getBoundingBox()); }
    static org.bukkit.util.BoundingBox shape(Block block) {
        var boxes = block.getBlockData().getCollisionShape(block.getLocation()).getBoundingBoxes();
        org.bukkit.util.BoundingBox result = null;
        for (var part : boxes) result = result == null ? part.clone() : result.union(part);
        return result;
    }
    public BoundingBox getCollisionBox(Block b) {
        var bounds = shape(b);
        return bounds == null ? BoundingBox.EMPTY : box(bounds);
    }
    public List<Entity> getPassengers(Entity e) { return e.getPassengers(); }
    public Entity getVehicle(Entity e) { return e.getVehicle(); }
    public void mount(Entity vehicle, Entity rider) { if (vehicle == null) rider.leaveVehicle(); else vehicle.addPassenger(rider); }
    public void attack(LivingEntity e, LivingEntity target) { e.attack(target); }
    public void setEndermanAngry(Enderman e, boolean value) { if (!value) e.setTarget(null); }
    public void setSitting(Ocelot e, boolean value) { if (e instanceof Sittable s) s.setSitting(value); }
    public void setSitting(Tameable e, boolean value) { if (e instanceof Sittable s) s.setSitting(value); }
    public void setCustomName(Entity e, Object text, String plain) {
        if (text instanceof Component c) e.customName(c); else e.setCustomName(plain);
    }
    public void setTextDisplayComponent(Entity e, Object value) {
        if (e instanceof TextDisplay display && value instanceof Component text) display.text(text);
    }
    public String getSoundPath(Sound sound) { return org.bukkit.Registry.SOUNDS.getKeyOrThrow(sound).toString(); }
    public Entity getSource(BlockCommandSender sender) { return null; }
    public void setOpWithoutSaving(Player p, boolean value) { if (p instanceof Human) p.setOp(value); }
    public InventoryView openAnvilInventory(Player p, Inventory inventory, String title) { return p.openInventory(inventory); }
    public void updateInventoryTitle(Player p, InventoryViewAPI view, String title) { p.getOpenInventory().setTitle(title); }
    public void sendComponent(Player p, Object text) {
        if (text instanceof Component c) p.sendMessage(c); else p.sendMessage(String.valueOf(text));
    }
    public GameProfile getProfile(Player p) { return p instanceof Human h ? h.gameProfile() : ProfileFetcher.profile(p); }
    public GameProfile fillProfileProperties(GameProfile p, boolean secure) {
        GameProfile found = ProfileFetcher.local(p.name());
        return found == null ? p : found;
    }
    public GameProfileRepository getGameProfileRepository() {
        return (names, callback) -> {
            for (String name : names) {
                GameProfile p = ProfileFetcher.local(name);
                if (p == null) callback.onProfileLookupFailed(name, new NoSuchElementException(name));
                else callback.onProfileLookupSucceeded(name, p.id());
            }
        };
    }
    public GameProfile getProfile(SkullMeta meta) {
        var p = meta.getPlayerProfile();
        if (p == null || p.getId() == null) return null;
        var result = new GameProfile(p.getId(), Objects.toString(p.getName(), ""));
        for (var v : p.getProperties()) result.properties().put(v.getName(),
            new com.mojang.authlib.properties.Property(v.getName(), v.getValue(), v.getSignature()));
        return result;
    }
    public void setProfile(SkullMeta meta, GameProfile profile) {
        var p = Bukkit.createProfile(profile.id(), profile.name());
        for (var v : profile.properties().values()) p.setProperty(
            new com.destroystokyo.paper.profile.ProfileProperty(v.name(), v.value(), v.signature()));
        meta.setPlayerProfile(p);
    }
    public void sendCameraPacket(Player p, Entity e) { Packets.send(p, Packets.camera(e.getEntityId())); }
    public boolean sendTabListAdd(Player p, Player npc) {
        if (!(npc instanceof Human h)) return false;
        Packets.send(p, h.info());
        return true;
    }
    public void sendTabListRemove(Player p, Collection<Player> players) {
        Packets.send(p, Packets.forget(players.stream().map(Player::getUniqueId).toList()));
    }
    public void sendPositionUpdate(Entity e, Iterable<Player> players, boolean pos, Float yaw, Float pitch, Float head) {
        var at = e.getLocation();
        if (yaw != null) at.setYaw(yaw);
        if (pitch != null) at.setPitch(pitch);
        int id = e.getEntityId();
        for (Player p : players) Packets.bundle(p, List.of(pos ? Packets.sync(id, at, at.getYaw(), e.isOnGround())
            : Packets.rotate(id, at.getYaw(), at.getPitch(), e.isOnGround()), Packets.head(id, head == null ? getHeadYaw(e) : head)));
    }
    public void playAnimation(PlayerAnimation anim, Player npc, Iterable<Player> viewers) {
        if (npc instanceof Human h) h.animate(anim, viewers);
    }
    public void sleep(Player p, boolean sleeping) {
        playAnimation(sleeping ? PlayerAnimation.SLEEP : PlayerAnimation.STOP_SLEEPING, p, getViewingPlayers(p));
    }
    public EntityPacketTracker getPacketTracker(Entity e) { return e instanceof Human h ? h : null; }
    public EntityPacketTracker createPacketTracker(Entity e, EntityPacketTracker.PacketBundler bundler) { return getPacketTracker(e); }
    public Collection<Player> getViewingPlayers(Entity e) {
        return e instanceof Human h ? List.copyOf(h.viewers) : e.getWorld().getPlayers();
    }
    public BlockBreaker getBlockBreaker(Entity e, Block b, BlockBreaker.BlockBreakerConfiguration config) { return null; }
    public List<EntityMetadataValue> getMetadata(Entity e) { return List.of(); }
    public void sendTeamPacket(Player p, Team team, int mode) {
        Packets.Team data = null;
        if (mode == 0 || mode == 2) {
            var color = team.getColor();
            int index = color == null ? -1 : Character.digit(color.getChar(), 16);
            data = new Packets.Team(team.displayName(), team.prefix(), team.suffix(),
                option(team.getOption(Team.Option.NAME_TAG_VISIBILITY)), option(team.getOption(Team.Option.COLLISION_RULE)),
                index, (team.allowFriendlyFire() ? 1 : 0) | (team.canSeeFriendlyInvisibles() ? 2 : 0));
        }
        Packets.send(p, Packets.team(team.getName(), mode, data, mode == 1 || mode == 2 ? List.of() : team.getEntries()));
    }
    private static int option(Team.OptionStatus status) {
        return switch (status) {
            case ALWAYS -> 0;
            case NEVER -> 1;
            case FOR_OWN_TEAM -> 2;
            case FOR_OTHER_TEAMS -> 3;
        };
    }
    public void replaceTrackerEntry(Entity e) {}
    public void addOrRemoveFromPlayerList(Entity e, boolean remove) {}
    public void removeFromServerPlayerList(Player p) {}
    public void registerEntityClass(Class<?> type, Object key) {}
    public void removeHookIfNecessary(FishHook hook) { hook.remove(); }
    public void setBoundingBox(Entity e, BoundingBox box) {}
    public void setDimensions(Entity e, EntityDim dim) {}
    public void setNavigationType(Entity e, NMS.MinecraftNavigationType type) {}
    public void setNoPhysics(Entity e, boolean value) {
        if (value && e instanceof LivingEntity living) living.setCollidable(false);
    }
    public void setStepHeight(Entity e, float height) {}
    public void updateNavigationWorld(Entity e, World world) { cancelMoveDestination(e); }
    public void updatePathfindingRange(NPC npc, float range) {}
}
