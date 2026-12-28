package nativehost;

import static nativehost.Convert.*;

import java.util.*;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.network.StatusClient;
import org.bukkit.util.CachedServerIcon;
import java.net.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.advancement.*;
import org.bukkit.block.*;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.server.*;
import org.bukkit.event.vehicle.*;
import org.bukkit.event.weather.*;
import org.bukkit.event.world.*;
import org.bukkit.event.enchantment.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.view.EnchantmentView;
import org.bukkit.enchantments.*;
import org.bukkit.util.Vector;
import org.bukkit.projectiles.ProjectileSource;
import org.mockbukkit.mockbukkit.entity.ItemMock;
import io.papermc.paper.block.bed.*;

record NEvents(List<Object> a) {
    private Object v(int n) { return a.get(n); }
    private int num(int n) { return i(v(n)); }
    private String str(int n) { return (String)v(n); }
    private boolean flag(int n) { return Boolean.TRUE.equals(v(n)); }
    private String upper(int n) { return str(n).replace("minecraft:","").toUpperCase(Locale.ROOT).replace('-','_'); }
    private <T extends Enum<T>> T kind(int n,T fallback) {
        try { return Enum.valueOf(fallback.getDeclaringClass(),upper(n)); }
        catch(IllegalArgumentException ex) { return fallback; }
    }
    private Player player(int n) { return v(n)==null?null:Host.server.player(v(n)); }
    private World world(int n) { return Host.server.getWorld(str(n)); }
    private World primary() { return Host.server.getWorlds().getFirst(); }
    private Entity entity(int n) { return NEntityLink.entity(v(n)); }
    private Entity byUuid(int n) { return v(n)==null?null:Host.server.getEntity(UUID.fromString(str(n))); }
    private LivingEntity living(int n) { return (LivingEntity)entity(n); }
    private Vehicle vehicle() { return (Vehicle)entity(0); }
    private Vector vector(int n) { var r=list(v(n)); return new Vector(d(r.get(0)),d(r.get(1)),d(r.get(2))); }
    private Location at(World w,int n) { return vector(n).toLocation(w); }
    private Location at(Entity e,int n) { return at(e.getWorld(),n).setDirection(e.getLocation().getDirection()); }
    private Block block(World w,Object pos) {
        if(pos==null) return null;
        var p=list(pos);
        return w.getBlockAt(i(p.get(0)),i(p.get(1)),i(p.get(2)));
    }
    private Block block(int w,int n) { return block(world(w),v(n)); }
    private Block local(int n) { return block(player(0).getWorld(),v(n)); }
    private List<Block> blocks(int n) {
        var out=new ArrayList<Block>();
        for(Object p:list(v(n))) out.add(block(world(0),p));
        return out;
    }
    private static List<List<Integer>> positions(List<Block> blocks) {
        return blocks.stream().map(b->List.of(b.getX(),b.getY(),b.getZ())).toList();
    }
    private BlockState state(Block block,String value) {
        BlockState s=block.getState();
        s.setBlockData(Host.server.createBlockData(value));
        return s;
    }
    private Material material(int n) { return Objects.requireNonNullElse(Material.matchMaterial(str(n)),Material.AIR); }
    private ItemStack stack(int n) { return new ItemStack(material(n)); }
    private Item dropped(Entity owner) {
        var s=stack(1); s.setAmount(num(2));
        ItemMock it=new ItemMock(Host.server,UUID.randomUUID(),s);
        it.setLocation(owner.getLocation());
        return it;
    }
    private static int told=-1;
    private org.bukkit.damage.DamageSource source() {
        return org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build();
    }
    private EntityDamageEvent.DamageCause cause(int n) {
        return switch(upper(n)) {
            case "PLAYER_ATTACK","MOB_ATTACK","ATTACK" -> EntityDamageEvent.DamageCause.ENTITY_ATTACK;
            case "ARROW","TRIDENT","THROWN","FIREBALL" -> EntityDamageEvent.DamageCause.PROJECTILE;
            default -> kind(n,EntityDamageEvent.DamageCause.CUSTOM);
        };
    }
    private static InetAddress address(String s) {
        try { return InetAddress.ofLiteral(s); }
        catch(IllegalArgumentException ex) { return InetAddress.getLoopbackAddress(); }
    }
    Object dispatch(String name) {
        Net.Login login=null;
        if(name.equals("async-player-pre-login") && str(5).indexOf(0)>=0) {
            login=Net.login(((Number)v(4)).longValue(),str(5),str(0),UUID.fromString(str(1)));
            if(login!=null && login.kick()!=null) return List.of(true,json(Component.text(login.kick())));
            if(login!=null) { a.set(0,login.name()); a.set(1,login.id().toString()); }
        }
        Event event=make(name);
        if(event==null) return null;
        boolean arrives=name.equals("creature-spawn") || name.equals("entity-spawn");
        if(arrives) org.mockbukkit.mockbukkit.entity.EntityMock.arriving=((EntityEvent)event).getEntity().getUniqueId();
        try { Events.fire(event); } finally { if(arrives) org.mockbukkit.mockbukkit.entity.EntityMock.arriving=null; }
        boolean cancel=event instanceof Cancellable c && c.isCancelled();
        return switch(event) {
            case EntityDamageEvent e -> List.of(cancel,e.getFinalDamage());
            case EntityDeathEvent e -> List.of(cancel,e.getDroppedExp());
            case EntityExplodeEvent e -> List.of(cancel,e.getYield(),positions(e.blockList()));
            case BlockExplodeEvent e -> List.of(cancel,e.getYield(),positions(e.blockList()));
            case EntityTargetEvent e -> Arrays.asList(cancel,e.getTarget()==null?null:e.getTarget().getEntityId());
            case EntityTeleportEvent e -> List.of(cancel || e.getTo()==null,coords(e.getTo()==null?e.getFrom().toVector():e.getTo().toVector()));
            case EntityCombustEvent e -> List.of(cancel,e.getDuration());
            case EntityRegainHealthEvent e -> List.of(cancel,e.getAmount());
            case EntityAirChangeEvent e -> List.of(cancel,e.getAmount());
            case EntityBreedEvent e -> List.of(cancel,e.getExperience());
            case EntityChangeBlockEvent e -> List.of(cancel,e.getBlockData().getAsString());
            case ExplosionPrimeEvent e -> List.of(cancel,e.getRadius(),e.getFire());
            case EntityExhaustionEvent e -> List.of(cancel,e.getExhaustion());
            case FoodLevelChangeEvent e -> List.of(cancel,e.getFoodLevel());
            case SlimeSplitEvent e -> List.of(cancel,e.getCount());
            case VehicleDamageEvent e -> List.of(cancel,e.getDamage());
            case PlayerExpChangeEvent e -> List.of(cancel,e.getAmount());
            case PlayerFishEvent e -> List.of(cancel,e.getExpToDrop());
            case PlayerItemDamageEvent e -> List.of(cancel,e.getDamage());
            case PlayerItemConsumeEvent e -> List.of(cancel,e.getItem().getType().getKey().getKey());
            case PlayerVelocityEvent e -> List.of(cancel,coords(e.getVelocity()));
            case PlayerEggThrowEvent e -> List.of(cancel,e.isHatching(),e.getNumHatches(),e.getHatchingType().getKey().getKey());
            case PlayerKickEvent e -> List.of(cancel,e.getReason());
            case PlayerLoginEvent e -> List.of(e.getResult()!=PlayerLoginEvent.Result.ALLOWED,json(e.kickMessage()));
            case AsyncPlayerPreLoginEvent e -> login==null ? List.of(e.getLoginResult()!=AsyncPlayerPreLoginEvent.Result.ALLOWED,json(e.kickMessage()))
                : Arrays.asList(e.getLoginResult()!=AsyncPlayerPreLoginEvent.Result.ALLOWED,json(e.kickMessage()),login.name(),login.id().toString(),login.textures(),login.signature());
            case PlayerPreLoginEvent e -> List.of(e.getResult()!=PlayerPreLoginEvent.Result.ALLOWED,json(Component.text(e.getKickMessage())));
            case PaperServerListPingEvent e -> Arrays.asList(cancel,json(e.motd()),e.getMaxPlayers(),e.shouldHidePlayers()?0:e.getNumPlayers(),e.getServerIcon()==null?null:e.getServerIcon().getData(),
                e.shouldHidePlayers()?List.of():e.getListedPlayers().stream().map(PaperServerListPingEvent.ListedPlayerInfo::name).toList());
            case BlockRedstoneEvent e -> List.of(false,e.getNewCurrent());
            case BlockDamageEvent e -> List.of(cancel,e.getInstaBreak());
            case BlockGrowEvent e -> List.of(cancel,e.getNewState().getBlockData().getAsString());
            case BlockDispenseEvent e -> List.of(cancel,e.getItem().getType().getKey().getKey());
            case SignChangeEvent e -> List.of(cancel,Arrays.asList(e.getLines()));
            case BlockExpEvent e -> List.of(cancel,e.getExpToDrop());
            case FurnaceSmeltEvent e -> List.of(cancel,e.getResult().getType().getKey().getKey());
            case FurnaceBurnEvent e -> List.of(cancel || !e.isBurning(),e.getBurnTime());
            case EnchantItemEvent e -> List.of(cancel,e.getExpLevelCost());
            case TimeSkipEvent e -> List.of(cancel,e.getSkipAmount());
            default -> List.of(cancel);
        };
    }
    private static List<Double> coords(Vector v) { return List.of(v.getX(),v.getY(),v.getZ()); }
    /** The enchanting table a player opened in the game, which only the server knows. */
    private EnchantmentView table(org.bukkit.inventory.ItemStack item) {
        var menu=new org.mockbukkit.mockbukkit.inventory.EnchantingInventoryMock(null);
        menu.setItem(item);
        return (EnchantmentView)org.mockbukkit.mockbukkit.inventory.PlayerInventoryViewMock.of(player(0),menu);
    }
    private Event make(String name) {
        switch(name) {
            case "player-exp-change": return new PlayerExpChangeEvent(player(0),num(1));
            case "trade-select": {
                if(!(player(0).getOpenInventory().getTopInventory() instanceof org.mockbukkit.mockbukkit.inventory.MerchantInventoryMock menu) || num(1)>=menu.getMerchant().getRecipeCount()) return null;
                menu.setSelectedRecipeIndex(num(1));
                return player(0).getOpenInventory() instanceof org.bukkit.inventory.view.MerchantView view?new org.bukkit.event.inventory.TradeSelectEvent(view,num(1)):null;
            }
            case "player-item-held": return new PlayerItemHeldEvent(player(0),num(1),num(2));
            case "player-changed-main-hand": return new PlayerChangedMainHandEvent(player(0),kind(1,MainHand.RIGHT));
            case "player-gamemode-change": return new PlayerGameModeChangeEvent(player(0),kind(2,GameMode.SURVIVAL));
            case "player-fish": {
                if(!(byUuid(3) instanceof FishHook hook)) return null;
                var e=new PlayerFishEvent(player(0),byUuid(1),hook,upper(5).equals("LEFT")?EquipmentSlot.OFF_HAND:EquipmentSlot.HAND,kind(4,PlayerFishEvent.State.FISHING));
                e.setExpToDrop(num(6)); return e;
            }
            case "player-interact-entity": return v(1)==null || upper(2).equals("ATTACK")?null:new PlayerInteractEntityEvent(player(0),entity(1));
            case "player-interact-at-entity": return v(1)==null?null:new PlayerInteractAtEntityEvent(player(0),entity(1),new Vector(d(v(2)),d(v(3)),d(v(4))),num(5)==0?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND);
            case "player-toggle-sneak": return new PlayerToggleSneakEvent(player(0),flag(1));
            case "player-toggle-flight": return new PlayerToggleFlightEvent(player(0),flag(1));
            case "player-toggle-sprint": return new PlayerToggleSprintEvent(player(0),flag(1));
            case "player-item-consume": {
                var hand=flag(2)?EquipmentSlot.OFF_HAND:EquipmentSlot.HAND;
                var held=player(0).getInventory().getItem(hand);
                // As a copy, and the bare item if another plugin took it away meanwhile.
                return new PlayerItemConsumeEvent(player(0),held!=null && held.getType()==material(1)?held.clone():stack(1),hand);
            }
            case "player-drop-item": return new PlayerDropItemEvent(player(0),dropped(player(0)));
            case "player-bed-enter": return new PlayerBedEnterEvent(player(0),local(1),PlayerBedEnterEvent.BedEnterResult.OK,new BedEnterAction() {
                public BedRuleResult canSleep() { return BedRuleResult.ALLOWED; }
                public BedRuleResult canSetSpawn() { return BedRuleResult.ALLOWED; }
                public BedEnterProblem problem() { return null; }
                public Component errorMessage() { return null; }
            });
            case "player-bed-leave": return new PlayerBedLeaveEvent(player(0),local(1),false);
            case "player-bucket-empty": return new PlayerBucketEmptyEvent(player(1),block(0,2),BlockFace.SELF,material(3),new ItemStack(Material.BUCKET));
            case "player-bucket-fill": return new PlayerBucketFillEvent(player(1),block(0,2),BlockFace.SELF,material(3),stack(3));
            case "player-changed-world": return new PlayerChangedWorldEvent(player(0),world(1));
            case "player-kick": return new PlayerKickEvent(player(0),str(1),"");
            case "player-level-change": return new PlayerLevelChangeEvent(player(0),num(1),num(2));
            case "player-statistic-increment": {
                for(Statistic stat:Statistic.values()) if(stat.getKey().getKey().equals(str(1).replace("minecraft:","")) && stat.getType()==Statistic.Type.UNTYPED) {
                    int old=player(0).getStatistic(stat);
                    return new PlayerStatisticIncrementEvent(player(0),stat,old,old+num(2));
                }
                return null;
            }
            case "player-swap-hands": {
                var inv=player(0).getInventory();
                return new PlayerSwapHandItemsEvent(player(0),inv.getItemInOffHand(),inv.getItemInMainHand());
            }
            case "player-velocity": return new PlayerVelocityEvent(player(0),vector(1));
            case "player-item-damage": return new PlayerItemDamageEvent(player(0),stack(1),num(2));
            case "player-item-break": return new PlayerItemBreakEvent(player(0),stack(1));
            case "player-animation": return new PlayerAnimationEvent(player(0),kind(1,PlayerAnimationType.ARM_SWING));
            case "player-resource-pack-status": {
                var status=switch(str(2)) {
                    case "DownloadSuccess" -> PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
                    case "DownloadFail" -> PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD;
                    case "ReloadFailed" -> PlayerResourcePackStatusEvent.Status.FAILED_RELOAD;
                    default -> PlayerResourcePackStatusEvent.Status.valueOf(str(2).replaceAll("([a-z])([A-Z])","$1_$2").toUpperCase(Locale.ROOT));
                };
                ((NPlayer)player(0)).packed(status);
                return new PlayerResourcePackStatusEvent(player(0),UUID.fromString(str(1)),status);
            }
            case "player-locale-change": return new PlayerLocaleChangeEvent(player(0),str(1));
            case "player-recipe-discover": return new PlayerRecipeDiscoverEvent(player(0),NamespacedKey.fromString(str(1)),true);
            case "player-harvest-block": return new PlayerHarvestBlockEvent(player(0),local(1),new ArrayList<>(list(v(2)).stream().map(Convert::item).toList()));
            case "player-shear-entity": return new PlayerShearEntityEvent(player(0),entity(1));
            case "player-leash-entity": return new PlayerLeashEntityEvent(entity(1),entity(2),player(0));
            case "player-unleash-entity": return new PlayerUnleashEntityEvent(entity(1),player(0));
            case "player-register-channel": return new PlayerRegisterChannelEvent(player(0),str(1));
            case "player-unregister-channel": return new PlayerUnregisterChannelEvent(player(0),str(1));
            case "player-egg-throw": return byUuid(1) instanceof Egg egg?new PlayerEggThrowEvent(player(0),egg,flag(2),(byte)num(3),kind(4,EntityType.CHICKEN)):null;
            case "player-advancement-done": return new PlayerAdvancementDoneEvent(player(0),new Earned(NamespacedKey.fromString(str(1))));
            case "player-login": {
                Player p=Main.candidate(list(v(0)));
                var asked=p.getVirtualHost();
                return new PlayerLoginEvent(p,asked==null?"":asked.getHostString()+":"+asked.getPort(),p.getAddress().getAddress());
            }
            case "async-player-pre-login": return new AsyncPlayerPreLoginEvent(str(0),address(str(2)),UUID.fromString(str(1)));
            case "player-pre-login": return new PlayerPreLoginEvent(str(0),address(str(2)),UUID.fromString(str(1)));
            case "server-list-ping": {
                var from=new InetSocketAddress(address(str(1)),0);
                var asked=InetSocketAddress.createUnresolved(str(0),Host.server.getPort());
                CachedServerIcon icon=v(5)==null?null:() -> str(5);
                var ping=new PaperServerListPingEvent(new StatusClient() {
                    public InetSocketAddress getSocketAddress() { return from; }
                    public InetSocketAddress getAddress() { return from; }
                    public int getProtocolVersion() { return Net.PROTOCOL; }
                    public InetSocketAddress getVirtualHost() { return asked; }
                },text(v(2)),num(4),num(3),Host.server.getMinecraftVersion(),Net.PROTOCOL,icon,"");
                for(Object n:list(v(6))) {
                    Player p=Host.server.getPlayerExact(n.toString());
                    ping.getListedPlayers().add(new PaperServerListPingEvent.ListedPlayerInfo(n.toString(),p==null?new UUID(0,0):p.getUniqueId()));
                }
                return ping;
            }
            case "server-load": return new ServerLoadEvent(kind(0,ServerLoadEvent.LoadType.STARTUP));
            default: return worldEvent(name);
        }
    }
    private Event worldEvent(String name) {
        switch(name) {
            case "block-redstone": return new BlockRedstoneEvent(block(0,2),num(3),num(4));
            case "block-burn": return new BlockBurnEvent(block(3,2));
            case "block-grow": return new BlockGrowEvent(block(0,5),state(block(0,5),str(4)));
            case "block-spread": return new BlockSpreadEvent(block(2,1),block(2,0),state(block(2,1),str(3)));
            case "block-damage": return new BlockDamageEvent(player(0),local(1),player(0).getInventory().getItemInMainHand(),flag(2));
            case "block-ignite": return new BlockIgniteEvent(block(primary(),v(0)),BlockIgniteEvent.IgniteCause.SPREAD,(Entity)null);
            case "block-from-to": return new BlockFromToEvent(block(0,1),block(0,2));
            case "block-form": return new BlockFormEvent(block(0,1),block(0,1).getState());
            case "block-fade": return new BlockFadeEvent(block(0,1),state(block(0,1),"minecraft:air"));
            case "block-dispense": return new BlockDispenseEvent(block(primary(),v(0)),stack(1),new Vector());
            case "block-explode": return new BlockExplodeEvent(block(0,1),block(0,1).getState(),blocks(3),f(v(2)),ExplosionResult.DESTROY);
            case "block-physics": return new BlockPhysicsEvent(block(0,1),block(0,2).getBlockData(),block(0,2));
            case "block-piston-extend": return new BlockPistonExtendEvent(block(0,1),blocks(3),kind(2,BlockFace.SELF));
            case "block-piston-retract": return new BlockPistonRetractEvent(block(0,1),blocks(3),kind(2,BlockFace.SELF));
            case "sign-change": return new SignChangeEvent(block(0,2),player(1),Arrays.copyOf(list(v(3)).toArray(String[]::new),4),flag(4)?Side.FRONT:Side.BACK);
            case "weather-change": return new WeatherChangeEvent(world(0),flag(1));
            case "thunder-change": return new ThunderChangeEvent(world(0),flag(1));
            case "world-load": return world(0) == null ? null : new WorldLoadEvent(world(0));
            case "world-unload": return world(0) == null ? null : new WorldUnloadEvent(world(0));
            case "world-init": return world(0) == null ? null : new WorldInitEvent(world(0));
            case "world-save": return new WorldSaveEvent(world(0));
            case "chunk-load": return new ChunkLoadEvent(world(0).getChunkAt(num(1),num(2)),Generation.loaded((NWorld)world(0),num(1),num(2)));
            case "chunk-populate": return new ChunkPopulateEvent(primary().getChunkAt(num(0),num(1)));
            case "chunk-unload": return new ChunkUnloadEvent(primary().getChunkAt(num(0),num(1)));
            case "entities-load","entities-unload": {
                var chunk=primary().getChunkAt(num(0),num(1));
                var entities=Arrays.asList(chunk.getEntities());
                return name.equals("entities-load")?new EntitiesLoadEvent(chunk,entities):new EntitiesUnloadEvent(chunk,entities);
            }
            case "furnace-smelt": return new FurnaceSmeltEvent(block(primary(),v(0)),stack(1),stack(2));
            case "furnace-burn": return new FurnaceBurnEvent(block(primary(),v(0)),stack(1),num(2));
            case "furnace-extract": return new FurnaceExtractEvent(player(0),local(1),stack(2),num(3),num(4));
            case "leaves-decay": return new LeavesDecayEvent(block(1,0));
            case "block-exp": return new BlockExpEvent(block(1,0),num(2));
            case "block-damage-abort": return new BlockDamageAbortEvent(player(0),block(2,1),item(v(3)));
            case "time-skip": return new TimeSkipEvent(primary(),primary().getDefaultClock(),ClockTimeSkipEvent.SkipReason.CUSTOM,((Number)v(0)).longValue());
            case "spawn-change": return new SpawnChangeEvent(world(0),new Location(world(0),vector(1).getX(),vector(1).getY(),vector(1).getZ(),f(v(2)),f(v(3))));
            case "block-fertilize": {
                var changes=new ArrayList<BlockState>();
                for(Object entry:list(v(3))) changes.add(state(block(world(1),list(entry).get(0)),(String)list(entry).get(1)));
                return new BlockFertilizeEvent(block(1,0),player(2),changes);
            }
            case "craft-item": {
                var recipe=Host.server.getRecipe(NamespacedKey.fromString(str(1)));
                if(recipe==null) return null;
                return new CraftItemEvent(recipe,player(0).getOpenInventory(),InventoryType.SlotType.RESULT,0,ClickType.LEFT,InventoryAction.PICKUP_ALL);
            }
            case "prepare-item-enchant": {
                EnchantmentView view=table(item(v(1)));
                var offers=new EnchantmentOffer[3];
                for(int j=0;j<Math.min(3,list(v(2)).size());j++) {
                    var r=list(list(v(2)).get(j));
                    int id=i(r.get(1));
                    var values=Registry.ENCHANTMENT.stream().toList();
                    if(id>=0 && id<values.size()) offers[j]=new EnchantmentOffer(values.get(id),i(r.get(2)),i(r.get(0)));
                }
                return new PrepareItemEnchantEvent(player(0),view,player(0).getLocation().getBlock(),item(v(1)),offers,num(3));
            }
            case "enchant-item": {
                var ench=new LinkedHashMap<Enchantment,Integer>();
                for(Object raw:list(v(4))) {
                    var pair=list(raw);
                    var e=Registry.ENCHANTMENT.get(NamespacedKey.minecraft((String)pair.get(0)));
                    if(e!=null) ench.put(e,i(pair.get(1)));
                }
                var clue=ench.entrySet().stream().findFirst().orElse(null);
                if(clue==null) return null;
                return new EnchantItemEvent(player(0),table(item(v(1))),player(0).getLocation().getBlock(),item(v(1)),num(3),ench,clue.getKey(),clue.getValue(),num(2));
            }
            default: return entityEvent(name);
        }
    }

    private Event entityEvent(String name) {
        if(name.equals("entity-explode")) return v(1)==null?null:new EntityExplodeEvent(entity(1),at(world(0),2),blocks(4),f(v(3)),ExplosionResult.DESTROY);
        Entity e=entity(0);
        if(e==null || name.startsWith("vehicle-") && !(e instanceof Vehicle)) return null;
        switch(name) {
            case "entity-death": return e instanceof LivingEntity l && !(l instanceof Player)?new EntityDeathEvent(l,source(),new ArrayList<>(),num(1)):null;
            case "entity-spawn":
                // Plugins know this one already, with its reason.
                if (told==e.getEntityId()) { told=-1; return null; }
                return switch(e) {
                    case ArmorStand stand -> new EntitySpawnEvent(stand);
                    case LivingEntity l -> new CreatureSpawnEvent(l,CreatureSpawnEvent.SpawnReason.DEFAULT);
                    case Item item -> new ItemSpawnEvent(item);
                    case Projectile shot -> { NEntityLink.owner(shot); yield new ProjectileLaunchEvent(shot); }
                    default -> new EntitySpawnEvent(e);
                };
            case "creature-spawn": told=e.getEntityId(); return e instanceof LivingEntity l?new CreatureSpawnEvent(l,kind(4,CreatureSpawnEvent.SpawnReason.DEFAULT)):null;
            case "entity-combust": return new EntityCombustEvent(e,f(v(1)));
            case "entity-pickup-item": return e instanceof LivingEntity l?new EntityPickupItemEvent(l,dropped(e),0):null;
            case "entity-target": return new EntityTargetEvent(e,entity(1),kind(2,EntityTargetEvent.TargetReason.UNKNOWN));
            case "entity-target-living-entity": return new EntityTargetLivingEntityEvent(e,living(1),kind(2,EntityTargetEvent.TargetReason.UNKNOWN));
            case "entity-teleport": return new EntityTeleportEvent(e,at(e,1),at(e,2));
            case "entity-change-block": return new EntityChangeBlockEvent(e,block(e.getWorld(),v(1)),Host.server.createBlockData(str(2)));
            case "entity-drop-item": return new EntityDropItemEvent(e,dropped(e));
            case "projectile-hit": {
                if(!(e instanceof Projectile projectile)) return null;
                Entity hit=entity(2);
                return new ProjectileHitEvent(projectile,hit,hit==null?at(e,1).getBlock():null);
            }
            case "entity-regain-health": return new EntityRegainHealthEvent(e,d(v(1)),EntityRegainHealthEvent.RegainReason.CUSTOM);
            case "entity-air-change": return new EntityAirChangeEvent(e,num(1));
            case "entity-mount": return new EntityMountEvent(e,entity(1));
            case "entity-dismount": return new EntityDismountEvent(e,entity(1));
            case "entity-toggle-glide": return new EntityToggleGlideEvent((LivingEntity)e,flag(1));
            case "entity-toggle-swim": return new EntityToggleSwimEvent((LivingEntity)e,flag(1));
            case "entity-breed": return new EntityBreedEvent(living(2),living(1),(LivingEntity)e,null,null,num(3));
            case "entity-tame": return new EntityTameEvent((LivingEntity)e,player(1));
            case "explosion-prime": return new ExplosionPrimeEvent(e,f(v(1)),flag(2));
            case "item-despawn": return new ItemDespawnEvent((Item)e,e.getLocation());
            case "item-merge": return new ItemMergeEvent((Item)e,(Item)entity(1));
            case "entity-break-door": return new EntityBreakDoorEvent((LivingEntity)e,block(e.getWorld(),v(1)),Material.AIR.createBlockData());
            case "entity-interact": return new EntityInteractEvent(e,block(e.getWorld(),v(1)));
            case "entity-enter-block": return new EntityEnterBlockEvent(e,block(e.getWorld(),v(1)));
            case "entity-combust-by-entity": return new EntityCombustByEntityEvent(entity(1),e,f(v(2)));
            case "entity-combust-by-block": return new EntityCombustByBlockEvent(block(e.getWorld(),v(1)),e,f(v(2)));
            case "firework-explode": return new FireworkExplodeEvent((Firework)e);
            case "entity-remove": return new EntityRemoveEvent(e,kind(1,EntityRemoveEvent.Cause.DISCARD));
            case "entity-resurrect": return new EntityResurrectEvent((LivingEntity)e);
            case "sheep-regrow-wool": return new SheepRegrowWoolEvent((Sheep)e);
            case "slime-split": return new SlimeSplitEvent((AbstractCubeMob)e,num(1));
            case "food-level-change": return new FoodLevelChangeEvent((HumanEntity)e,num(1));
            case "entity-block-form": return new EntityBlockFormEvent(e,block(2,1),state(block(2,1),str(3)));
            case "entity-exhaustion": return new EntityExhaustionEvent((HumanEntity)e,EntityExhaustionEvent.ExhaustionReason.UNKNOWN,f(v(1)));
            case "vehicle-create": return new VehicleCreateEvent((Vehicle)e);
            case "vehicle-damage": return new VehicleDamageEvent((Vehicle)e,source(),entity(2),d(v(1)));
            case "vehicle-destroy": return new VehicleDestroyEvent((Vehicle)e,source(),entity(1));
            case "vehicle-enter": return new VehicleEnterEvent((Vehicle)e,entity(1));
            case "vehicle-exit": return new VehicleExitEvent((Vehicle)e,living(1));
            case "vehicle-move": return new VehicleMoveEvent((Vehicle)e,at(e,1),at(e,2));
            case "vehicle-update": return new VehicleUpdateEvent((Vehicle)e);
            case "vehicle-block-collision": return new VehicleBlockCollisionEvent((Vehicle)e,block(e.getWorld(),v(1)));
            case "vehicle-entity-collision": return new VehicleEntityCollisionEvent((Vehicle)e,entity(1));
            default: return null;
        }
    }
    private record Earned(NamespacedKey key) implements Advancement {
        public NamespacedKey getKey() { return key; }
        public Collection<String> getCriteria() { return List.of(); }
        public AdvancementRequirements getRequirements() { return null; }
        public io.papermc.paper.advancement.AdvancementDisplay getDisplay() { return null; }
        public Component displayName() { return Component.text(key.toString()); }
        public Advancement getParent() { return null; }
        public Collection<Advancement> getChildren() { return List.of(); }
        public Advancement getRoot() { return this; }
    }
}
