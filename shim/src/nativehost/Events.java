package nativehost;

import static nativehost.Convert.*;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerChangedMainHandEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.event.world.ChunkPopulateEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldSaveEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.vehicle.VehicleCreateEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.event.vehicle.VehicleUpdateEvent;
import org.bukkit.event.enchantment.PrepareItemEnchantEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerStatisticIncrementEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.EntityToggleSwimEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.player.PlayerPreLoginEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerEggThrowEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerLocaleChangeEvent;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityEnterBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.FireworkExplodeEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.SheepRegrowWoolEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.block.BlockExpEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.world.TimeSkipEvent;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.event.vehicle.VehicleBlockCollisionEvent;
import org.bukkit.event.vehicle.VehicleEntityCollisionEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.world.SpawnChangeEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.EntityExhaustionEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Server events turned into Bukkit events. The class list is also the list of supported events. */
public final class Events {
    /** Wire name of each supported event. PlayerEvent subclasses not listed here are refused by the translator. */
    static final Map<String, List<Class<? extends Event>>> SUPPORTED = new LinkedHashMap<>();

    static {
        SUPPORTED.put("join", List.of(PlayerJoinEvent.class));
        SUPPORTED.put("quit", List.of(PlayerQuitEvent.class));
        SUPPORTED.put("chat", List.of(AsyncPlayerChatEvent.class, AsyncChatEvent.class));
        SUPPORTED.put("command", List.of(PlayerCommandPreprocessEvent.class));
        SUPPORTED.put("break", List.of(BlockBreakEvent.class));
        SUPPORTED.put("place", List.of(BlockPlaceEvent.class));
        SUPPORTED.put("teleport", List.of(PlayerTeleportEvent.class));
        SUPPORTED.put("move", List.of(PlayerMoveEvent.class));
        SUPPORTED.put("interact", List.of(PlayerInteractEvent.class));
        SUPPORTED.put("damage", List.of(EntityDamageEvent.class));
        SUPPORTED.put("death", List.of(PlayerDeathEvent.class));
        SUPPORTED.put("respawn", List.of(PlayerRespawnEvent.class));
        SUPPORTED.put("click", List.of(InventoryClickEvent.class));
        SUPPORTED.put("close", List.of(InventoryCloseEvent.class));
        SUPPORTED.put("player-exp-change", List.of(PlayerExpChangeEvent.class));
        SUPPORTED.put("player-item-held", List.of(PlayerItemHeldEvent.class));
        SUPPORTED.put("trade-select", List.of(org.bukkit.event.inventory.TradeSelectEvent.class));
        SUPPORTED.put("player-changed-main-hand", List.of(PlayerChangedMainHandEvent.class));
        SUPPORTED.put("player-gamemode-change", List.of(PlayerGameModeChangeEvent.class));
        SUPPORTED.put("player-fish", List.of(PlayerFishEvent.class));
        SUPPORTED.put("player-interact-entity", List.of(PlayerInteractEntityEvent.class));
        SUPPORTED.put("player-toggle-sneak", List.of(PlayerToggleSneakEvent.class));
        SUPPORTED.put("player-toggle-flight", List.of(PlayerToggleFlightEvent.class));
        SUPPORTED.put("player-toggle-sprint", List.of(PlayerToggleSprintEvent.class));
        SUPPORTED.put("block-redstone", List.of(BlockRedstoneEvent.class));
        SUPPORTED.put("block-burn", List.of(BlockBurnEvent.class));
        SUPPORTED.put("block-grow", List.of(BlockGrowEvent.class));
        SUPPORTED.put("server-list-ping", List.of(ServerListPingEvent.class, com.destroystokyo.paper.event.server.PaperServerListPingEvent.class));
        SUPPORTED.put("chunk-load", List.of(ChunkLoadEvent.class));
        SUPPORTED.put("entity-death", List.of(EntityDeathEvent.class));
        SUPPORTED.put("entity-spawn", List.of(EntitySpawnEvent.class, CreatureSpawnEvent.class, ItemSpawnEvent.class, ProjectileLaunchEvent.class));
        SUPPORTED.put("creature-spawn", List.of(CreatureSpawnEvent.class));
        SUPPORTED.put("entity-combust", List.of(EntityCombustEvent.class));
        SUPPORTED.put("entity-explode", List.of(EntityExplodeEvent.class));
        SUPPORTED.put("entity-pickup-item", List.of(EntityPickupItemEvent.class));
        SUPPORTED.put("entity-target", List.of(EntityTargetEvent.class));
        SUPPORTED.put("entity-teleport", List.of(EntityTeleportEvent.class));
        SUPPORTED.put("player-item-consume", List.of(PlayerItemConsumeEvent.class));
        SUPPORTED.put("player-drop-item", List.of(PlayerDropItemEvent.class));
        SUPPORTED.put("player-bed-enter", List.of(PlayerBedEnterEvent.class));
        SUPPORTED.put("player-bed-leave", List.of(PlayerBedLeaveEvent.class));
        SUPPORTED.put("player-bucket-empty", List.of(PlayerBucketEmptyEvent.class));
        SUPPORTED.put("player-bucket-fill", List.of(PlayerBucketFillEvent.class));
        SUPPORTED.put("block-damage", List.of(BlockDamageEvent.class));
        SUPPORTED.put("block-ignite", List.of(BlockIgniteEvent.class));
        SUPPORTED.put("block-from-to", List.of(BlockFromToEvent.class));
        SUPPORTED.put("block-form", List.of(BlockFormEvent.class));
        SUPPORTED.put("block-fade", List.of(BlockFadeEvent.class));
        SUPPORTED.put("block-dispense", List.of(BlockDispenseEvent.class));
        SUPPORTED.put("block-explode", List.of(BlockExplodeEvent.class));
        SUPPORTED.put("block-physics", List.of(BlockPhysicsEvent.class));
        SUPPORTED.put("block-piston-extend", List.of(BlockPistonExtendEvent.class));
        SUPPORTED.put("block-piston-retract", List.of(BlockPistonRetractEvent.class));
        SUPPORTED.put("sign-change", List.of(SignChangeEvent.class));
        SUPPORTED.put("weather-change", List.of(WeatherChangeEvent.class));
        SUPPORTED.put("thunder-change", List.of(ThunderChangeEvent.class));
        SUPPORTED.put("world-load", List.of(WorldLoadEvent.class));
        SUPPORTED.put("world-unload", List.of(WorldUnloadEvent.class));
        SUPPORTED.put("chunk-populate", List.of(ChunkPopulateEvent.class));
        SUPPORTED.put("chunk-unload", List.of(ChunkUnloadEvent.class));
        SUPPORTED.put("world-init", List.of(WorldInitEvent.class));
        SUPPORTED.put("world-save", List.of(WorldSaveEvent.class));
        SUPPORTED.put("craft-item", List.of(CraftItemEvent.class));
        SUPPORTED.put("furnace-smelt", List.of(FurnaceSmeltEvent.class));
        SUPPORTED.put("furnace-burn", List.of(FurnaceBurnEvent.class));
        SUPPORTED.put("furnace-extract", List.of(FurnaceExtractEvent.class));
        SUPPORTED.put("vehicle-create", List.of(VehicleCreateEvent.class));
        SUPPORTED.put("vehicle-damage", List.of(VehicleDamageEvent.class));
        SUPPORTED.put("vehicle-destroy", List.of(VehicleDestroyEvent.class));
        SUPPORTED.put("vehicle-enter", List.of(VehicleEnterEvent.class));
        SUPPORTED.put("vehicle-exit", List.of(VehicleExitEvent.class));
        SUPPORTED.put("vehicle-move", List.of(VehicleMoveEvent.class));
        SUPPORTED.put("vehicle-update", List.of(VehicleUpdateEvent.class));
        SUPPORTED.put("prepare-item-enchant", List.of(PrepareItemEnchantEvent.class));
        SUPPORTED.put("enchant-item", List.of(EnchantItemEvent.class));
        SUPPORTED.put("leaves-decay", List.of(LeavesDecayEvent.class));
        SUPPORTED.put("entity-change-block", List.of(EntityChangeBlockEvent.class));
        SUPPORTED.put("entity-drop-item", List.of(EntityDropItemEvent.class));
        SUPPORTED.put("entity-target-living-entity", List.of(EntityTargetLivingEntityEvent.class));
        SUPPORTED.put("projectile-hit", List.of(ProjectileHitEvent.class));
        SUPPORTED.put("async-player-pre-login", List.of(AsyncPlayerPreLoginEvent.class));
        SUPPORTED.put("player-advancement-done", List.of(PlayerAdvancementDoneEvent.class));
        SUPPORTED.put("player-changed-world", List.of(PlayerChangedWorldEvent.class));
        SUPPORTED.put("player-kick", List.of(PlayerKickEvent.class));
        SUPPORTED.put("player-level-change", List.of(PlayerLevelChangeEvent.class));
        SUPPORTED.put("player-statistic-increment", List.of(PlayerStatisticIncrementEvent.class));
        SUPPORTED.put("player-swap-hands", List.of(PlayerSwapHandItemsEvent.class));
        SUPPORTED.put("player-velocity", List.of(PlayerVelocityEvent.class));
        SUPPORTED.put("entity-regain-health", List.of(EntityRegainHealthEvent.class));
        SUPPORTED.put("entity-air-change", List.of(EntityAirChangeEvent.class));
        SUPPORTED.put("entity-mount", List.of(EntityMountEvent.class));
        SUPPORTED.put("entity-dismount", List.of(EntityDismountEvent.class));
        SUPPORTED.put("entity-toggle-glide", List.of(EntityToggleGlideEvent.class));
        SUPPORTED.put("entity-toggle-swim", List.of(EntityToggleSwimEvent.class));
        SUPPORTED.put("player-item-damage", List.of(PlayerItemDamageEvent.class));
        SUPPORTED.put("entity-breed", List.of(EntityBreedEvent.class));
        SUPPORTED.put("entity-tame", List.of(EntityTameEvent.class));
        SUPPORTED.put("explosion-prime", List.of(ExplosionPrimeEvent.class));
        SUPPORTED.put("item-despawn", List.of(ItemDespawnEvent.class));
        SUPPORTED.put("item-merge", List.of(ItemMergeEvent.class));
        SUPPORTED.put("player-item-break", List.of(PlayerItemBreakEvent.class));
        SUPPORTED.put("block-spread", List.of(BlockSpreadEvent.class));
        SUPPORTED.put("player-pre-login", List.of(PlayerPreLoginEvent.class));
        SUPPORTED.put("player-interact-at-entity", List.of(PlayerInteractAtEntityEvent.class));
        SUPPORTED.put("player-egg-throw", List.of(PlayerEggThrowEvent.class));
        SUPPORTED.put("player-animation", List.of(PlayerAnimationEvent.class));
        SUPPORTED.put("player-locale-change", List.of(PlayerLocaleChangeEvent.class));
        SUPPORTED.put("entity-break-door", List.of(EntityBreakDoorEvent.class));
        SUPPORTED.put("entity-interact", List.of(EntityInteractEvent.class));
        SUPPORTED.put("entity-enter-block", List.of(EntityEnterBlockEvent.class));
        SUPPORTED.put("entity-combust-by-entity", List.of(EntityCombustByEntityEvent.class));
        SUPPORTED.put("entity-combust-by-block", List.of(EntityCombustByBlockEvent.class));
        SUPPORTED.put("firework-explode", List.of(FireworkExplodeEvent.class));
        SUPPORTED.put("entity-remove", List.of(EntityRemoveEvent.class));
        SUPPORTED.put("entity-resurrect", List.of(EntityResurrectEvent.class));
        SUPPORTED.put("sheep-regrow-wool", List.of(SheepRegrowWoolEvent.class));
        SUPPORTED.put("slime-split", List.of(SlimeSplitEvent.class));
        SUPPORTED.put("food-level-change", List.of(FoodLevelChangeEvent.class));
        SUPPORTED.put("block-exp", List.of(BlockExpEvent.class));
        SUPPORTED.put("block-damage-abort", List.of(BlockDamageAbortEvent.class));
        SUPPORTED.put("time-skip", List.of(TimeSkipEvent.class));
        SUPPORTED.put("player-recipe-discover", List.of(PlayerRecipeDiscoverEvent.class));
        SUPPORTED.put("player-harvest-block", List.of(PlayerHarvestBlockEvent.class));
        SUPPORTED.put("player-shear-entity", List.of(PlayerShearEntityEvent.class));
        SUPPORTED.put("player-leash-entity", List.of(PlayerLeashEntityEvent.class));
        SUPPORTED.put("player-unleash-entity", List.of(PlayerUnleashEntityEvent.class));
        SUPPORTED.put("player-register-channel", List.of(PlayerRegisterChannelEvent.class));
        SUPPORTED.put("player-unregister-channel", List.of(PlayerUnregisterChannelEvent.class));
        SUPPORTED.put("vehicle-block-collision", List.of(VehicleBlockCollisionEvent.class));
        SUPPORTED.put("vehicle-entity-collision", List.of(VehicleEntityCollisionEvent.class));
        SUPPORTED.put("player-portal", List.of(PlayerPortalEvent.class));
        SUPPORTED.put("player-login", List.of(PlayerLoginEvent.class));
        SUPPORTED.put("server-load", List.of(ServerLoadEvent.class));
        SUPPORTED.put("spawn-change", List.of(SpawnChangeEvent.class));
        SUPPORTED.put("entity-block-form", List.of(EntityBlockFormEvent.class));
        SUPPORTED.put("entity-exhaustion", List.of(EntityExhaustionEvent.class));
        SUPPORTED.put("entities-load", List.of(EntitiesLoadEvent.class));
        SUPPORTED.put("entities-unload", List.of(EntitiesUnloadEvent.class));
        SUPPORTED.put("block-fertilize", List.of(BlockFertilizeEvent.class));
        SUPPORTED.put("console", List.of(ServerCommandEvent.class));
    }

    private Events() {}

    private static final Map<Class<?>, HandlerList> LISTS = new HashMap<>();

    static boolean used(Class<? extends Event> c) {
        HandlerList l = LISTS.computeIfAbsent(c, k -> {
            try { return (HandlerList) k.getMethod("getHandlerList").invoke(null); } catch (ReflectiveOperationException e) { return new HandlerList(); }
        });
        return l.getRegisteredListeners().length > 0;
    }

    static List<Object> wanted() {
        List<Object> out = new ArrayList<>();
        for (var e : SUPPORTED.entrySet()) if (e.getValue().stream().anyMatch(Events::used)) out.add(e.getKey());
        if (!Host.server.getMessenger().getIncomingChannels().isEmpty()) out.add("payload");
        return out;
    }

    /** For the people who look for a fault: every event and whether a plugin refused it. */
    static final boolean SHOW = new java.io.File(Host.server.getPluginsFolder(), ".show-events").exists();

    /** Of the same kind as on the original server: by an entity, by a block or neither. */
    private static EntityDamageEvent damage(org.bukkit.entity.Entity victim, EntityDamageEvent.DamageCause cause, double amount, List<Object> a) {
        if (NEntityLink.entity(a.get(3)) instanceof org.bukkit.entity.Entity by) {
            if (by instanceof org.bukkit.entity.Projectile shot && a.get(4) != null && shot.getShooter() == null && org.bukkit.Bukkit.getEntity(UUID.fromString((String) a.get(4))) instanceof org.bukkit.projectiles.ProjectileSource who) shot.setShooter(who);
            cause = switch (cause) {
                case BLOCK_EXPLOSION, ENTITY_EXPLOSION -> EntityDamageEvent.DamageCause.ENTITY_EXPLOSION;
                case THORNS, SONIC_BOOM, FALLING_BLOCK, LIGHTNING, FALL, DRAGON_BREATH, MAGIC -> cause;
                default -> by instanceof org.bukkit.entity.Projectile ? EntityDamageEvent.DamageCause.PROJECTILE : EntityDamageEvent.DamageCause.ENTITY_ATTACK;
            };
            return new org.bukkit.event.entity.EntityDamageByEntityEvent(by, victim, cause, amount);
        }
        boolean block = switch (cause) { case LAVA, CONTACT, HOT_FLOOR, BLOCK_EXPLOSION, FIRE, CAMPFIRE -> true; default -> a.get(5) != null; };
        if (!block) return new EntityDamageEvent(victim, cause, amount);
        List<Object> at = a.get(5) == null ? null : list(a.get(5));
        Location in = victim.getLocation();
        Block by = at != null ? in.getWorld().getBlockAt(i(at.get(0)), i(at.get(1)), i(at.get(2))) : cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION ? null
            : cause == EntityDamageEvent.DamageCause.HOT_FLOOR ? in.getBlock().getRelative(BlockFace.DOWN) : in.getBlock();
        return new org.bukkit.event.entity.EntityDamageByBlockEvent(by, victim, cause, amount);
    }

    static void fire(Event e) {
        Host.server.getPluginManager().callEvent(e);
        if (SHOW) System.err.println("event " + e.getEventName() + (e instanceof org.bukkit.event.Cancellable c && c.isCancelled() ? " cancelled" : "") + (e instanceof EntityDamageEvent d ? " " + d.getEntity().getType() + " " + d.getCause() : ""));
        if (e instanceof EntityDamageEvent d && !d.isCancelled()) d.getEntity().setLastDamageCause(d);
    }

    static Object handle(String name, List<Object> a) {
        NServer s = Host.server;
        switch (name) {
            case "payload" -> {
                NPlayer p = s.player(a.get(0));
                if (p == null) return null;
                String channel = (String) a.get(1);
                byte[] data = (byte[]) a.get(2);
                boolean on = channel.equals("minecraft:register");
                if (on || channel.equals("minecraft:unregister")) {
                    for (String c : new String(data, java.nio.charset.StandardCharsets.UTF_8).split("\0")) if (!c.isEmpty()) { if (on) p.addChannel(c); else p.removeChannel(c); }
                } else s.getMessenger().dispatchIncomingMessage(p, channel, data);
                return null;
            }
            case "join" -> {
                NPlayer p = Main.arrive(list(a.get(0)));
                PlayerJoinEvent e = new PlayerJoinEvent(p, a.get(1) == null ? null : text(a.get(1)));
                fire(e);
                return e.joinMessage() == null ? null : json(e.joinMessage());
            }
            case "quit" -> {
                NPlayer p = (NPlayer) s.getPlayer(UUID.fromString((String) a.get(0)));
                if (p == null) return a.get(1);
                PlayerQuitEvent e = new PlayerQuitEvent(p, a.get(1) == null ? null : text(a.get(1)), PlayerQuitEvent.QuitReason.DISCONNECTED);
                fire(e);
                Main.leave(p);
                Net.left(p.getUniqueId());
                return e.quitMessage() == null ? null : json(e.quitMessage());
            }
            case "chat" -> { return chat(s.player(a.get(0)), (String) a.get(1), false); }
            case "command" -> {
                PlayerCommandPreprocessEvent e = new PlayerCommandPreprocessEvent(s.player(a.get(0)), (String) a.get(1), new HashSet<>(s.getOnlinePlayers()));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getMessage());
            }
            case "break" -> {
                BlockBreakEvent e = new BlockBreakEvent(block(a, 1), s.player(a.get(0)));
                e.setExpToDrop(i(a.get(5)));
                e.setDropItems(b(a.get(6)));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getExpToDrop(), e.isDropItems());
            }
            case "place" -> {
                NPlayer p = s.player(a.get(0));
                NBlock at = block(a, 1);
                BlockPlaceEvent e = new BlockPlaceEvent(at, at.getState(), at, p.getInventory().getItemInMainHand(), p, true, EquipmentSlot.HAND);
                NBlock.placing = new NBlock.Placing(at, (String) a.get(5));
                try { fire(e); } finally { NBlock.placing = null; }
                return Arrays.asList(e.isCancelled() || !e.canBuild());
            }
            case "teleport", "move" -> {
                NPlayer p = s.player(a.get(0));
                Location from = place(a.get(1)), to = place(a.get(2));
                PlayerMoveEvent e = name.equals("move") ? new PlayerMoveEvent(p, from, to)
                    : new PlayerTeleportEvent(p, from, to, PlayerTeleportEvent.TeleportCause.valueOf((String) a.get(3)));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getTo().equals(to) ? null : place(e.getTo()));
            }
            case "player-portal" -> {
                Location from = place(a.get(1)), to = place(a.get(2));
                boolean nether = "NETHER_PORTAL".equals(a.get(3)), up = to.getWorld().getEnvironment() != org.bukkit.World.Environment.NETHER;
                PlayerPortalEvent e = new PlayerPortalEvent(s.player(a.get(0)), from, to, PlayerTeleportEvent.TeleportCause.valueOf((String) a.get(3)), up ? 128 : 16, nether, 16);
                fire(e);
                Location chosen = e.getTo();
                if (e.isCancelled() || chosen == null || chosen.getWorld() == null) return Arrays.asList(true, null);
                if (chosen.equals(to)) return Arrays.asList(false, null);
                if (nether) chosen = Portals.exit(chosen, e.getCanCreatePortal());
                return chosen == null ? Arrays.asList(true, null) : Arrays.asList(false, place(chosen));
            }
            case "interact" -> {
                NPlayer p = s.player(a.get(0));
                Block at = a.get(3) == null ? null : block(a, 2);
                EquipmentSlot hand = b(a.get(7)) ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
                ItemStack held = p.getInventory().getItem(hand);
                // No item for an empty hand.
                PlayerInteractEvent e = new PlayerInteractEvent(p, Action.valueOf((String) a.get(1)), held == null || held.isEmpty() ? null : held, at,
                    a.get(6) == null ? BlockFace.SELF : BlockFace.valueOf((String) a.get(6)), hand);
                fire(e);
                return e.useInteractedBlock() == Event.Result.DENY || e.useItemInHand() == Event.Result.DENY && at == null;
            }
            case "damage" -> {
                var p = NEntityLink.entity(a.get(0));
                EntityDamageEvent.DamageCause cause;
                try { cause = EntityDamageEvent.DamageCause.valueOf((String) a.get(1)); } catch (IllegalArgumentException x) { cause = EntityDamageEvent.DamageCause.CUSTOM; }
                EntityDamageEvent e = damage(p, cause, d(a.get(2)), a);
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getFinalDamage());
            }
            case "death" -> {
                NPlayer p = s.player(a.get(0));
                List<ItemStack> drops = new ArrayList<>();
                if (!b(a.get(3))) for (ItemStack item : p.getInventory().getContents()) {
                    if (item != null && !item.isEmpty() && !item.containsEnchantment(org.bukkit.enchantments.Enchantment.VANISHING_CURSE)) drops.add(item.clone());
                }
                var last = p.getLastDamageCause();
                PlayerDeathEvent e = new PlayerDeathEvent(p, last != null ? last.getDamageSource() : org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(), new ArrayList<>(drops), i(a.get(2)), text(a.get(1)), true);
                var before = e.deathMessage();
                e.setKeepInventory(b(a.get(3)));
                fire(e);
                if (!e.isCancelled() && !e.getDrops().equals(drops)) {
                    // The server drops what the player holds: other drops are ours to make.
                    Location at = p.getLocation();
                    if (!e.getKeepInventory()) p.getInventory().clear();
                    for (ItemStack item : e.getDrops()) if (item != null && !item.isEmpty()) at.getWorld().dropItemNaturally(at, item);
                }
                return Arrays.asList(e.isCancelled(), Objects.equals(before, e.deathMessage()) ? (Object) false : e.deathMessage() == null ? null : json(e.deathMessage()), e.getDroppedExp(), e.getKeepInventory());
            }
            case "respawn" -> {
                Location at = place(a.get(1));
                PlayerRespawnEvent e = new PlayerRespawnEvent(s.player(a.get(0)), at, false);
                fire(e);
                return e.getRespawnLocation().equals(at) ? null : place(e.getRespawnLocation());
            }
            case "click" -> {
                return Menus.click(s.player(a.get(0)), (String) a.get(1), i(a.get(2)), i(a.get(3)), a.get(4), a.get(5));
            }
            case "close" -> {
                NPlayer p = s.player(a.get(0));
                if (p != null && p.menu != null) { Menus.pull(p, a.get(1)); Menus.close(p, false); }
                return null;
            }
            case "console" -> {
                ServerCommandEvent e = new ServerCommandEvent(s.getConsoleSender(), (String) a.get(0));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getCommand());
            }
            default -> { return new NEvents(a).dispatch(name); }
        }
    }

    private static NBlock block(List<Object> a, int at) {
        return new org.bukkit.craftbukkit.block.CraftBlock((NWorld) Host.server.getWorld((String) a.get(at)), i(a.get(at + 1)), i(a.get(at + 2)), i(a.get(at + 3)));
    }

    /** null: refused. [message, null]: normal chat. [message, texts by player, console text]: format made by a plugin. */
    private static Object chat(NPlayer p, String message, boolean own) {
        NServer s = Host.server;
        ChatRenderer renderer = ChatRenderer.defaultRenderer();
        // The server would show the account name.
        boolean custom = !p.displayName().equals(Component.text(p.getName())), cancelled = false;
        if (used(AsyncPlayerChatEvent.class)) {
            AsyncPlayerChatEvent e = new AsyncPlayerChatEvent(false, p, message, new HashSet<Player>(s.getOnlinePlayers()));
            String format = e.getFormat();
            fire(e);
            cancelled = e.isCancelled();
            message = e.getMessage();
            if (!e.getFormat().equals(format)) {
                custom = true;
                Component c = OldText.read(String.format(e.getFormat(), p.getDisplayName(), message));
                renderer = (src, name, msg, viewer) -> c;
            }
        }
        Component body = Component.text(message);
        if (used(AsyncChatEvent.class)) {
            Set<Audience> viewers = new HashSet<>(s.getOnlinePlayers());
            viewers.add(s.getConsoleSender());
            AsyncChatEvent e = new AsyncChatEvent(false, p, viewers, renderer, body, body, new Unsigned(p.getUniqueId(), message));
            e.setCancelled(cancelled);
            fire(e);
            cancelled = e.isCancelled();
            if (e.renderer() != renderer) custom = true;
            renderer = e.renderer();
            if (!e.message().equals(body)) {
                body = e.message();
                String plain = PlainTextComponentSerializer.plainText().serialize(body);
                if (!Component.text(plain).equals(body)) custom = true;
                message = plain;
            }
        }
        if (cancelled) return null;
        if (!custom && !own) return Arrays.asList(message, null, null);
        List<Object> texts = new ArrayList<>();
        for (Player v : s.getOnlinePlayers()) texts.add(List.of(v.getUniqueId().toString(), json(renderer.render(p, p.displayName(), body, v))));
        return Arrays.asList(message, texts, json(renderer.render(p, p.displayName(), body, s.getConsoleSender())));
    }

    /** A plugin makes a player speak: the other plugins hear it as if it had been typed. */
    static void say(NPlayer p, String message) {
        if (!(chat(p, message, true) instanceof List<?> l)) return;
        for (Object t : (List<?>) l.get(1)) {
            Player to = Host.server.getPlayer(UUID.fromString((String) ((List<?>) t).get(0)));
            if (to != null) to.sendMessage(text(((List<?>) t).get(1)));
        }
        Host.server.getConsoleSender().sendMessage(text(l.get(2)));
    }

    private record Unsigned(UUID who, String message) implements net.kyori.adventure.chat.SignedMessage {
        @Override public java.time.Instant timestamp() { return java.time.Instant.now(); }
        @Override public long salt() { return 0; }
        @Override public Signature signature() { return null; }
        @Override public Component unsignedContent() { return null; }
        @Override public net.kyori.adventure.identity.Identity identity() { return net.kyori.adventure.identity.Identity.identity(who); }
    }
}
