package com.comphenix.protocol;

import com.comphenix.protocol.events.*;
import com.comphenix.protocol.injector.PacketConstructor;
import com.comphenix.protocol.injector.InternalManager;
import com.comphenix.protocol.injector.ListenerManager;
import com.comphenix.protocol.timing.*;
import com.comphenix.protocol.injector.netty.WirePacket;
import com.comphenix.protocol.utility.MinecraftVersion;
import com.google.common.collect.ImmutableSet;
import io.netty.buffer.*;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import net.kyori.adventure.key.Key;
import io.netty.channel.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.function.BiConsumer;
import java.util.function.Function;
import nativehost.Packets;
import net.minecraft.network.protocol.game.Frame;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;

public class NativeManager implements InternalManager,ListenerManager,Listener {
    private static final String KEY="protocollib";
    private static final Key INIT=Key.key("protocollib","status");
    private final Set<PacketListener> listeners=new CopyOnWriteArraySet<>();
    private final Map<PacketType,List<PacketListener>> routes=new ConcurrentHashMap<>();
    private final Set<PacketType> warned=ConcurrentHashMap.newKeySet();
    private final Set<Channel> channels=ConcurrentHashMap.newKeySet();
    private volatile NativeAsync async;
    private volatile boolean debug;
    private volatile boolean closed;

    private final Function<Player,Channel> channel;
    private final BiConsumer<Player,byte[]> send;
    protected NativeManager(com.comphenix.protocol.error.ErrorReporter reporter,com.comphenix.protocol.scheduler.ProtocolScheduler scheduler) {
        this();
        async=new NativeAsync(reporter,scheduler);
        async.setManager(this);
    }
    NativeManager() { this(Packets::channel,Packets::send); }
    NativeManager(Function<Player,Channel> channel,BiConsumer<Player,byte[]> send) {
        this.channel=channel; this.send=send;
    }
    static ListeningWhitelist whitelist(PacketListener l,boolean out) {
        return out ? l.getSendingWhitelist() : l.getReceivingWhitelist();
    }
    private synchronized void rebuild() {
        Map<PacketType,List<PacketListener>> next=new HashMap<>();
        for (PacketListener l:listeners) for (boolean out:new boolean[]{false,true}) {
            ListeningWhitelist w=whitelist(l,out);
            if (!ListeningWhitelist.isEmpty(w)) for (PacketType t:w.getTypes()) if (t.isServer()==out)
                next.computeIfAbsent(t,k->new ArrayList<>()).add(l);
        }
        next.forEach((t,list)->list.sort(Comparator.comparingInt(l->whitelist(l,t.isServer()).getPriority().getSlot())));
        routes.keySet().retainAll(next.keySet()); routes.putAll(next);
    }
    public void addPacketListener(PacketListener l) { if (listeners.add(Objects.requireNonNull(l))) rebuild(); }
    public void removePacketListener(PacketListener l) { if (listeners.remove(l)) rebuild(); }
    public void removePacketListeners(Plugin p) { if (listeners.removeIf(l->l.getPlugin()==p)) rebuild(); }
    public ImmutableSet<PacketListener> getPacketListeners() { return ImmutableSet.copyOf(listeners); }
    public void verifyWhitelist(PacketListener l,ListeningWhitelist w) { Objects.requireNonNull(w); }
    private Set<PacketType> filter(boolean out) {
        Set<PacketType> set=new HashSet<>();
        for (PacketType t:routes.keySet()) if (out==t.isServer()) set.add(t);
        return set;
    }
    public Set<PacketType> getSendingFilterTypes() { return filter(true); }
    public Set<PacketType> getReceivingFilterTypes() { return filter(false); }
    @EventHandler(priority=EventPriority.LOWEST)
    public void join(PlayerJoinEvent e) { attach(e.getPlayer()); }
    @EventHandler public void disable(PluginDisableEvent e) {
        removePacketListeners(e.getPlugin());
        if (async!=null && !closed) async.unregisterAsyncHandlers(e.getPlugin());
    }
    @EventHandler public void quit(PlayerQuitEvent e) {
        if (async!=null && !closed) async.removePlayer(e.getPlayer());
    }
    public boolean isDebug() { return debug; }
    public void setDebug(boolean enabled) { debug=enabled; }
    public void registerEvents(org.bukkit.plugin.PluginManager plugins,Plugin owner) {
        start();
        plugins.registerEvents(this,owner);
        owner.getServer().getOnlinePlayers().forEach(this::attach);
    }
    public boolean hasInboundListener(PacketType t) { return !t.isServer() && routes.containsKey(t); }
    public boolean hasOutboundListener(PacketType t) { return t.isServer() && routes.containsKey(t); }
    public boolean hasMainThreadListener(PacketType t) {
        for (var listener:routes.getOrDefault(t,List.of())) {
            var options=whitelist(listener,t.isServer()).getOptions();
            if (t.isServer() ? !options.contains(ListenerOptions.ASYNC) : options.contains(ListenerOptions.SYNC)) return true;
        }
        return false;
    }
    void start() {
        ChannelInitializeListenerHolder.addListener(INIT,c->{
            c.pipeline().addBefore("decoder",KEY+"-handshake",new ChannelInboundHandlerAdapter() {
                public void channelRead(ChannelHandlerContext ctx,Object msg) {
                    ctx.pipeline().remove(this);
                    if (msg instanceof ByteBuf bytes && statusHandshake(bytes.duplicate())) {
                        channels.add(c); c.closeFuture().addListener(f->channels.remove(c));
                        ctx.pipeline().addBefore("decoder",KEY,new Hook(null,true));
                    }
                    ctx.fireChannelRead(msg);
                }
            });
        });
    }
    private static boolean statusHandshake(ByteBuf b) {
        try {
            if (Frame.id(b,0,true)!=0) return false;
            Frame.id(b,0,true);
            int length=Frame.id(b,0,true);
            if (length<0 || length>1024) return false;
            b.skipBytes(length+2);
            return Frame.id(b,0,true)==1;
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) { return false; }
    }
    void attach(Player p) {
        Channel c=channel.apply(p);
        if (!channels.add(c)) return;
        c.closeFuture().addListener(f->channels.remove(c));
        c.pipeline().addBefore("decoder",KEY,new Hook(p));
    }
    public void close() {
        closed=true;
        ChannelInitializeListenerHolder.removeListener(INIT);
        for (Channel c:channels) if (c.pipeline().get(KEY)!=null) c.pipeline().remove(KEY);
        channels.clear(); listeners.clear(); routes.clear();
        if (async!=null) async.cleanupAll();
    }
    public boolean isClosed() { return closed; }
    public AsynchronousManager getAsynchronousManager() { return async; }
    public void invokeInboundPacketListeners(PacketEvent event) { notifyListeners(event,false); }
    public void invokeOutboundPacketListeners(PacketEvent event) { notifyListeners(event,true); }
    private void notifyListeners(PacketEvent event,boolean out) {
        PacketType t=event.getPacketType();
        var timing=out ? TimingListenerType.SYNC_OUTBOUND : TimingListenerType.SYNC_INBOUND;
        for (PacketListener l:routes.getOrDefault(t,List.of())) {
            boolean monitor=whitelist(l,out).getPriority()==ListenerPriority.MONITOR;
            if (!event.isFiltered() && !monitor) continue;
            event.setReadOnly(monitor);
            try {
                TimingTrackerManager.get(l,timing).track(t,()->{
                    if (out) l.onPacketSending(event); else l.onPacketReceiving(event);
                });
            } catch (RuntimeException | LinkageError e) {
                l.getPlugin().getLogger().log(Level.WARNING,"Listener failed for "+t.name(),e);
            }
        }
        event.setReadOnly(false);
    }
    PacketContainer dispatch(Player p,PacketContainer packet,NetworkMarker marker,boolean filters) {
        PacketType t=packet.getType();
        boolean out=t.isServer();
        PacketEvent event=out ? PacketEvent.fromServer(this,packet,marker,p,filters)
                              : PacketEvent.fromClient(this,packet,marker,p,filters);
        if (filters && p!=null && async!=null && async.hasAsynchronousListeners(event)) event.setAsyncMarker(async.createAsyncMarker());
        notifyListeners(event,out);
        if (event.isCancelled()) return null;
        if (event.getAsyncMarker()!=null && async!=null && !event.getAsyncMarker().isAsyncCancelled()) {
            if (!out) return async.receive(event);
            async.enqueueSyncPacket(event,event.getAsyncMarker()); return null;
        }
        return event.getPacket();
    }
    static byte[] encode(PacketContainer p) {
        return encode(WirePacket.fromPacket(p));
    }
    private static byte[] encode(WirePacket packet) {
        ByteBuf b=packet.serialize();
        try { return ByteBufUtil.getBytes(b); } finally { b.release(); }
    }
    final class Hook extends ChannelDuplexHandler {
        private final Player player;
        private boolean bypass,inbound;
        private List<Runnable> queued;
        private final boolean status;
        Hook(Player player) { this(player,false); }
        Hook(Player player,boolean status) { this.player=player; this.status=status; }
        Object process(Object msg,boolean out) {
            if (bypass || !(msg instanceof ByteBuf original) || routes.isEmpty()) return msg;
            ByteBuf b=original.duplicate();
            PacketType t=null;
            try {
                int id=Frame.id(b,0,true);
                if (status ? !out || id!=0 : out && id==0) return msg;
                t=PacketTypeLookup.wire(out,id);
                if (t==null || !routes.containsKey(t)) return msg;
                PacketContainer packet=new PacketContainer(t,Frame.decode(t,b));
                if (packet.getId()!=id) return msg;
                PacketContainer result=dispatch(player,packet,null,true);
                if (result==null) { original.release(); return null; }
                byte[] data=encode(result);
                ByteBuf replacement=Unpooled.wrappedBuffer(data);
                if (ByteBufUtil.equals(original,replacement)) { replacement.release(); return msg; }
                original.release();
                return replacement;
            } catch (RuntimeException | LinkageError e) {
                if (t!=null && warned.add(t) && ProtocolLibrary.getPlugin()!=null)
                    ProtocolLibrary.getPlugin().getLogger().warning("Passing through "+t.name()+" ("+e.getClass().getSimpleName()+")");
                return msg;
            }
        }
        public void channelRead(ChannelHandlerContext ctx,Object msg) {
            if (bypass) { ctx.fireChannelRead(msg); return; }
            boolean active=inbound;
            var saved=queued;
            queued=null;
            inbound=true;
            try {
                Object value=process(msg,false);
                if (value!=null) ctx.fireChannelRead(value);
                // Pumpkin consumes only the first result. Only cancellation frees that slot.
                if (queued!=null) {
                    inbound=false;
                    queued.forEach(Runnable::run);
                }
            } finally { inbound=active; queued=saved; }
        }
        public void write(ChannelHandlerContext ctx,Object msg,ChannelPromise promise) {
            Object value=process(msg,true);
            if (value!=null) ctx.write(value,promise); else promise.trySuccess();
        }
    }
    private void inject(Player p,PacketContainer packet,NetworkMarker marker,boolean filters,boolean out) {
        if (packet.getType().isServer()!=out) throw new IllegalArgumentException("Wrong packet direction");
        Channel c=channel.apply(p);
        Runnable run=()->{
            if (closed || !c.isActive()) return;
            PacketContainer result=dispatch(p,packet,marker,filters);
            if (result==null) return;
            byte[] data=encode(result);
            Hook hook=(Hook)c.pipeline().get(KEY);
            boolean previous=hook!=null && hook.bypass;
            if (hook!=null) hook.bypass=true;
            try {
                if (out) send.accept(p,data);
                else c.pipeline().fireChannelRead(Unpooled.wrappedBuffer(data));
            } finally { if (hook!=null) hook.bypass=previous; }
        };
        if (!out && c.eventLoop().inEventLoop() && c.pipeline().get(KEY) instanceof Hook hook && hook.inbound) {
            if (hook.queued==null) hook.queued=new ArrayList<>();
            hook.queued.add(run);
        } else {
            if (!out && ProtocolLibrary.getPlugin()!=null && warned.add(packet.getType()))
                ProtocolLibrary.getPlugin().getLogger().warning("Unsolicited inbound packets only reach the local pipeline. The bridge has no receive operation.");
            c.eventLoop().execute(run);
        }
    }
    public void sendServerPacket(Player p,PacketContainer packet) { sendServerPacket(p,packet,true); }
    public void sendServerPacket(Player p,PacketContainer packet,boolean filters) { sendServerPacket(p,packet,null,filters); }
    public void sendServerPacket(Player p,PacketContainer packet,NetworkMarker marker,boolean filters) { inject(p,packet,marker,filters,true); }
    public void receiveClientPacket(Player p,PacketContainer packet) { receiveClientPacket(p,packet,true); }
    public void receiveClientPacket(Player p,PacketContainer packet,boolean filters) { receiveClientPacket(p,packet,null,filters); }
    public void receiveClientPacket(Player p,PacketContainer packet,NetworkMarker marker,boolean filters) { inject(p,packet,marker,filters,false); }
    public void sendWirePacket(Player p,WirePacket packet) {
        byte[] data=encode(packet);
        channel.apply(p).eventLoop().execute(()->send.accept(p,data));
    }
    public void sendWirePacket(Player p,int id,byte[] bytes) { sendWirePacket(p,new WirePacket(id,bytes)); }
    public void broadcastServerPacket(PacketContainer packet) { broadcastServerPacket(packet,Bukkit.getOnlinePlayers()); }
    public void broadcastServerPacket(PacketContainer packet,Collection<? extends Player> players) {
        for (Player p:players) sendServerPacket(p,packet.shallowClone());
    }
    public void broadcastServerPacket(PacketContainer packet,Entity e,boolean self) {
        List<Player> players=getEntityTrackers(e);
        if (self && e instanceof Player p && !players.contains(p)) players.add(p);
        broadcastServerPacket(packet,players);
    }
    public void broadcastServerPacket(PacketContainer packet,Location center,int radius) {
        broadcastServerPacket(packet,center.getWorld().getNearbyPlayers(center,radius));
    }
    public int getProtocolVersion(Player p) { return 779; }
    public MinecraftVersion getMinecraftVersion() { return MinecraftVersion.getCurrentVersion(); }
    public PacketContainer createPacket(PacketType t) { return new PacketContainer(t); }
    public PacketContainer createPacket(PacketType t,boolean defaults) { return createPacket(t); }
    public PacketConstructor createPacketConstructor(PacketType t,Object... args) { return PacketConstructor.DEFAULT.withPacket(t,args); }
    public Entity getEntityFromID(World w,int id) {
        for (Entity e:w.getEntities()) if (e.getEntityId()==id) return e;
        return null;
    }
    public List<Player> getEntityTrackers(Entity e) { return new ArrayList<>(e.getTrackedBy()); }
    public void updateEntity(Entity e,List<Player> viewers) {
        for (Player p:viewers) if (p.canSee(e)) {
            p.hideEntity(ProtocolLibrary.getPlugin(),e); p.showEntity(ProtocolLibrary.getPlugin(),e);
        }
    }
}
