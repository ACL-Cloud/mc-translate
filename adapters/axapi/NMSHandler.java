package ROOT.axapi.nms.v26_4;

import ROOT.axapi.AxPlugin;
import ROOT.axapi.gui.*;
import ROOT.axapi.items.HashGenerator;
import ROOT.axapi.items.component.DataComponentImpl;
import ROOT.axapi.items.components.DataComponent;
import ROOT.axapi.items.nbt.*;
import ROOT.axapi.items.nbt.Tag;
import ROOT.axapi.loot.LootContextParams;
import ROOT.axapi.loot.LootTable;
import ROOT.axapi.nms.v26_4.entity.PacketEntity;
import ROOT.axapi.nms.wrapper.*;
import ROOT.axapi.packet.*;
import ROOT.axapi.packet.wrapper.PacketWrapper;
import ROOT.axapi.selection.*;
import ROOT.axapi.serializers.Serializer;
import ROOT.axapi.utils.PlayerTextures;
import io.netty.buffer.ByteBuf;
import io.netty.channel.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import nativehost.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.loot.LootContext;

public final class NMSHandler implements ROOT.axapi.nms.NMSHandler {
    private static final Map<UUID,int[]> screens = new ConcurrentHashMap<>();
    private final Components components = new Components();
    public NMSHandler() { new Windows(AxPlugin.getPlugin(AxPlugin.class)); }
    public Serializer<Object,Component> componentSerializer() {
        return new Serializer<>() {
            public Component serialize(Object o) { return (Component)o; }
            public Object deserialize(Component c) { return c; }
        };
    }
    public int getProtocolVersionId(Player p) { return Net.PROTOCOL; }
    public PacketEntity createEntity(EntityType type,Location l) { return new PacketEntity(type,l); }
    public CompoundTag newTag() { return new Tags(); }
    public ListTag newListTag() { return new Tags.Sequence(); }
    public DataComponentImpl dataComponents() { return components; }
    public DataComponent<?> getDataComponent(String id) { return components.lookup(id); }
    public ServerPlayerWrapper dummyPlayer() { return new User(null); }
    public FriendlyByteBuf newBuf() { return new Buffer(); }
    public void openSignInput(SignInput input) {
        var p = input.getPlayer();
        var l = input.getLocation();
        Packets.send(p,Packets.block(l,Blocks.id("minecraft:oak_sign")));
        Packets.send(p,Packets.signText(l,input.getLines()));
        Packets.send(p,Packets.sign(l,true));
    }
    public void openAnvilInput(AnvilInput input) {
        // The bridge opens chest rows only. Collect the rename on a sign, then expose the result at slot 2.
        var plugin = AxPlugin.getPlugin(AxPlugin.class);
        var original = input.itemStack().toBukkit().clone();
        Component name = original.hasItemMeta() ? original.getItemMeta().displayName() : null;
        Component[] lines = {name==null ? Component.empty() : name,Component.empty(),input.title(),Component.empty()};
        new SignInput(input.player(),lines,(p,text) -> Bukkit.getScheduler().runTask(plugin,() -> {
            if (!p.isOnline() || AnvilInput.get(p)!=input) return;
            Inventory inv = Bukkit.createInventory(null,9,input.title());
            inv.setItem(0,original);
            var result = original.clone();
            result.editMeta(meta -> meta.displayName(Component.text(text[0])));
            inv.setItem(2,result);
            Listener listener = new Listener() {
                @EventHandler public void click(InventoryClickEvent event) {
                    if (event.getInventory()!=inv) return;
                    event.setCancelled(true);
                    try { input.event().accept(event); }
                    finally { event.setCancelled(true); }
                }
                @EventHandler public void close(InventoryCloseEvent event) {
                    if (event.getInventory()!=inv) return;
                    HandlerList.unregisterAll(this);
                    if (AnvilInput.remove(p)==input) input.closeEvent().accept(event);
                }
            };
            Bukkit.getPluginManager().registerEvents(listener,plugin);
            var view = p.openInventory(inv);
            if (view==null || view.getTopInventory()!=inv) {
                HandlerList.unregisterAll(listener);
                AnvilInput.remove(p);
            }
        })).open();
    }
    public void setTitle(Inventory inv,Component title) {
        for (var p : Bukkit.getOnlinePlayers()) {
            var view = p.getOpenInventory();
            if (view.getTopInventory() != inv) continue;
            view.setTitle(LegacyComponentSerializer.legacySection().serialize(title));
            var screen = screens.get(p.getUniqueId());
            if (screen == null) continue;
            var slots = new ArrayList<>(Arrays.asList(inv.getContents()));
            for (int i=9;i<45;i++) slots.add(p.getInventory().getItem(i%36));
            Packets.bundle(p,List.of(Packets.screen(screen[0],screen[1],title),
                Packets.content(screen[0],0,slots,view.getCursor())));
        }
    }
    public LootTable lootTable(Key key) {
        return params -> {
            var table = Bukkit.getLootTable(NamespacedKey.fromString(key.asString()));
            if (table == null) return List.of();
            var pos = (Location)params.params().get(LootContextParams.ORIGIN);
            var context = new LootContext.Builder(pos == null ? params.world().getSpawnLocation() : pos);
            if (params.params().get(LootContextParams.THIS_ENTITY) instanceof Entity e) context.lootedEntity(e);
            if (params.params().get(LootContextParams.LAST_DAMAGE_PLAYER) instanceof Player p) context.killer(p);
            return new ArrayList<>(table.populateLoot(new Random(),context.build()));
        };
    }
    @SuppressWarnings("unchecked")
    public <T extends WrapperMapper<?>> T mapper(String id) {
        WrapperMapper<?> mapper = switch (id) {
            case "item_stack" -> Stack::new;
            case "server_player" -> value -> new User((Player)value);
            case "server" -> value -> new HostServer();
            case "world" -> value -> new Level((World)value);
            default -> throw new IllegalArgumentException(id);
        };
        return (T)mapper;
    }

    private record HostServer() implements ServerWrapper {
        public void update(boolean force) {}
        public Server wrapped() { return Bukkit.getServer(); }
        public Object asMinecraft() { return wrapped(); }
        public int nextEntityId() { return Packets.nextId(); }
        public OfflinePlayer getCachedOfflinePlayer(String name) { return Bukkit.getOfflinePlayerIfCached(name); }
        public Object transformPacket(FriendlyByteBuf buf) { return ((Buffer)buf).bytes(); }
        public String listPackets(PacketSide side) {
            var names = new StringJoiner("\n");
            for (int i=0;i<256;i++) {
                var type = side == PacketSide.SERVER_BOUND ? ServerboundPacketTypes.forPacketId(i) : ClientboundPacketTypes.forPacketId(i);
                if (type != null) names.add(i+" "+type);
            }
            return names.toString();
        }
        public Tag serializeComponentAsNBT(Component c) { return () -> c; }
    }
    private record Level(World wrapped) implements WorldWrapper {
        public void update(boolean force) {}
        public Object asMinecraft() { return wrapped; }
        public List<ServerPlayerWrapper> players() { return wrapped.getPlayers().stream().map(ServerPlayerWrapper::wrap).toList(); }
        public BlockSetter setter() {
            return new BlockSetter() {
                public void setBlock(int x,int y,int z,BlockData data) { wrapped.getBlockAt(x,y,z).setBlockData(data,false); }
                public void finalise() {}
            };
        }
        public ParallelBlockSetter parallelSetter() { throw new UnsupportedOperationException("Parallel block edits"); }
        public void setBlockOwner(Location l,String texture) {
            if (l.getBlock().getState() instanceof org.bukkit.block.Skull skull) {
                var profile = Bukkit.createProfile(UUID.randomUUID(),"axapi");
                profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures",texture));
                skull.setPlayerProfile(profile);
                skull.update();
            }
        }
    }
    private record User(Player wrapped) implements ServerPlayerWrapper {
        public void update(boolean force) {}
        public Object asMinecraft() { return wrapped; }
        public double getX() { return wrapped.getLocation().getX(); }
        public double getZ() { return wrapped.getLocation().getZ(); }
        public double getBase(Attribute a) { var attr = wrapped.getAttribute(a); return attr == null ? 0 : attr.getBaseValue(); }
        public void message(Component message) { wrapped.sendMessage(message); }
        public HashGenerator hashGenerator() { return Objects::hashCode; }
        public PlayerTextures textures() {
            if (wrapped != null) for (var x : wrapped.getPlayerProfile().getProperties())
                if (x.getName().equals("textures")) return new PlayerTextures(x.getValue(),x.getSignature());
            return new PlayerTextures(null,null);
        }
        public void sendPacket(Object packet) {
            if (packet instanceof PacketWrapper w) packet = w.cached();
            if (packet instanceof byte[] data) Packets.send(wrapped,data);
        }
        public void inject() {
            UUID id = wrapped.getUniqueId();
            Packets.watchScreen(wrapped,AXAPI_HANDLER+"_screen",(win,type) -> screens.put(id,new int[]{win,type}));
            var pipe = Packets.channel(wrapped).pipeline();
            if (pipe.get(AXAPI_HANDLER) != null) return;
            pipe.addBefore("decoder",AXAPI_HANDLER,new ChannelInboundHandlerAdapter() {
                @Override public void channelRead(ChannelHandlerContext ctx,Object msg) {
                    try {
                        if (msg instanceof ByteBuf data) {
                            var in = data.duplicate();
                            PacketType type = switch (Packets.readInt(in)) {
                                case 1 -> ServerboundPacketTypes.ATTACK;
                                case 26 -> ServerboundPacketTypes.INTERACT;
                                case 62 -> ServerboundPacketTypes.SIGN_UPDATE;
                                default -> null;
                            };
                            if (type != null) PacketEvents.INSTANCE.callEvent(new PacketEvent(wrapped,PacketSide.SERVER_BOUND,type,
                                () -> new Buffer(in.duplicate())));
                        }
                    } finally { ctx.fireChannelRead(msg); }
                }
            });
        }
        public void uninject() {
            screens.remove(wrapped.getUniqueId());
            Packets.watchScreen(wrapped,AXAPI_HANDLER+"_screen",null);
            var pipe = Packets.channel(wrapped).pipeline();
            if (pipe.get(AXAPI_HANDLER) != null) pipe.remove(AXAPI_HANDLER);
        }
    }
}
