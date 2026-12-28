package nativehost;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.AbstractChannel;
import io.netty.channel.AbstractServerChannel;
import io.netty.channel.Channel;
import io.netty.channel.ChannelConfig;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelMetadata;
import io.netty.channel.ChannelOutboundBuffer;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.DefaultChannelConfig;
import io.netty.channel.DefaultEventLoop;
import io.netty.channel.EventLoop;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.MessageToMessageEncoder;
import io.netty.util.ReferenceCountUtil;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client connections for plugins that work on packets. The game server owns the sockets; each connection has a pipeline here, with
 * the handler names plugins expect, and every packet goes through it when a plugin added something to it.
 */
public final class Net {
    /** The version this server speaks. */
    public static final int PROTOCOL = 779;
    private static final Map<Long, Client> CLIENTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Client> BY_PLAYER = new ConcurrentHashMap<>();
    private static EventLoop loop;
    private static Server server;
    private static boolean on;

    private Net() {}

    /** Nothing starts for plugins that never look at connections. */
    static synchronized EventLoop loop() {
        if (loop == null) loop = thread(0);
        return loop;
    }
    /** The connections share these, each one stays on the same. */
    private static final EventLoop[] SHARED = new EventLoop[2];
    private static EventLoop thread(int n) {
        return new DefaultEventLoop(r -> { Thread t = new Thread(r, "Netty Server IO #" + n); t.setDaemon(true); return t; }) {
            /** Writes asked by other threads wait their turn behind what the server has sent, as in the original server. */
            @Override public void execute(Runnable task) {
                if (!inEventLoop() && task.getClass().getName().startsWith("io.netty.channel.AbstractChannelHandlerContext")) {
                    Client c = writer(task);
                    if (c == null || !c.defer(task)) super.execute(() -> late(List.of(task)));
                }
                else super.execute(task);
            }
        };
    }
    /** The write under way comes from another thread. Loop threads only, one connection at a time. */
    private static final ThreadLocal<Boolean> LATE = new ThreadLocal<>();
    private static void late(List<Runnable> tasks) {
        LATE.set(true);
        try { tasks.forEach(Runnable::run); } finally { LATE.remove(); }
    }

    /** Writes with nothing between them, at the place a single one would have. */
    static void together(Channel to, Runnable writes) {
        if (to.eventLoop().inEventLoop()) to.eventLoop().execute(writes);
        else if (!(to instanceof Client c) || !c.defer(writes)) to.eventLoop().execute(() -> late(List.of(writes)));
    }

    private static java.lang.reflect.Field ctx;
    /** Whose write this is; null: not a write, or not one to a client. */
    private static Client writer(Runnable task) {
        if (!task.getClass().getName().endsWith("$WriteTask")) return null;
        try {
            if (ctx == null) { var f = task.getClass().getDeclaredField("ctx"); f.setAccessible(true); ctx = f; }
            return ctx.get(task) instanceof ChannelHandlerContext x && x.channel() instanceof Client c ? c : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (SHOWN.add("writes")) Main.log.log(java.util.logging.Level.WARNING, "Writes of plugins", e);
            return null;
        }
    }
    private static synchronized EventLoop loop(Client c) {
        int n = (int) (c.id & 1);
        if (SHARED[n] == null) SHARED[n] = thread(n + 1);
        return SHARED[n];
    }

    /** Before plugins load, when one of them has code for connections. */
    static void open() {
        server = new Server();
        ChannelFuture f = loop().register(server);
        f.syncUninterruptibly();
        MinecraftServer.getServer().getConnection().channels().add(f);
    }

    /** Asks for packets once a plugin has put something in a pipeline. */
    static void check() {
        if (on) { versions(); return; }
        if (server == null) { if (!Skins.any()) return; open(); }
        boolean want = Skins.any() || !ChannelInitializeListenerHolder.getListeners().isEmpty() || server.pipeline().names().size() > server.own;
        for (Client c : CLIENTS.values()) want |= c.pipeline().names().size() > c.own;
        if (want) { on = true; Host.cast("packets", true); }
    }

    private static Object told;
    /** Tells the server which other versions of the game it may let in: those a plugin translates. */
    private static void versions() {
        var via = Host.server.getPluginManager().getPlugin("ViaVersion");
        if (via == null || !via.isEnabled()) return;
        try {
            Object api = Class.forName("com.viaversion.viaversion.api.Via").getMethod("getAPI").invoke(null);
            Object all = Class.forName("com.viaversion.viaversion.api.ViaAPI").getMethod("getSupportedVersions").invoke(api);
            if (all.equals(told)) return;
            told = all;
            List<Object> l = new ArrayList<>();
            for (Object v : (Iterable<?>) all) if (!v.equals(PROTOCOL)) l.add(v);
            if (!l.isEmpty()) Host.call("net.versions", l);
        } catch (ReflectiveOperationException | IllegalArgumentException e) { // not ready before the first ticks
            if (SHOWN.add("versions")) Main.log.log(java.util.logging.Level.FINE, "versions", e);
        }
    }

    static ServerPlayer handle(NPlayer p) {
        Client c = BY_PLAYER.get(p.getUniqueId());
        // Someone who has just left: plugins still read who it was.
        if (c == null && !p.isOnline()) return new ServerPlayer(p, null);
        if (c == null) c = client(((Number) Host.call("p.conn", p.getUniqueId().toString())).longValue(), p);
        if (c.handle == null || c.handle.getBukkitEntity() != p) c.handle = new ServerPlayer(p, c.connection);
        return c.handle;
    }

    /** A connection seen for the first time while its player is in game: plugins get the first exchanges they expect to see. */
    private static Client client(long id, NPlayer p) {
        Client c = CLIENTS.computeIfAbsent(id, k -> new Client(k, new InetSocketAddress(p.getAddress() == null ? "127.0.0.1" : p.getAddress().getHostString(), 1)));
        BY_PLAYER.put(p.getUniqueId(), c);
        if (!c.begun) {
            c.accept();
            c.begin(p.getUniqueId(), p.getName());
        }
        return c;
    }

    /** Who a plugin says this client is; null: nobody knows better. */
    record Login(UUID id, String name, String textures, String signature, String kick) {}

    /**
     * A client whose address carries what another program says about its player: the plugin of that program reads it from the two first
     * packets, as objects, and answers with a profile it vouches for.
     */
    static Login login(long id, String address, String name, UUID claimed) {
        if (server == null || server.pipeline().names().size() == server.own && ChannelInitializeListenerHolder.getListeners().isEmpty()) return null;
        Client c = new Client(id, new InetSocketAddress("127.0.0.1", 1));
        if (CLIENTS.putIfAbsent(id, c) != null) return null;
        c.accept();
        c.begun = true;
        var listener = new net.minecraft.server.network.ServerLoginPacketListenerImpl();
        c.connection.packetListener = listener;
        c.eventLoop().execute(() -> {
            c.pipeline().fireChannelRead(new net.minecraft.network.protocol.handshake.ClientIntentionPacket(PROTOCOL, address, Host.server.getPort(), net.minecraft.network.protocol.handshake.ClientIntent.LOGIN));
            c.pipeline().fireChannelRead(new net.minecraft.network.protocol.login.ServerboundHelloPacket(name, claimed));
        });
        var profile = listener.answer(10);
        if (listener.kick != null) return new Login(claimed, name, null, null, listener.kick);
        UUID who = profile == null || profile.id() == null ? claimed : profile.id();
        String called = profile == null || profile.name() == null ? name : profile.name();
        c.begun = false;
        c.begin(who, called);
        if (profile == null) return null;
        String[] skin = {null, null};
        profile.properties().get("textures").stream().findFirst().ifPresent(t -> { skin[0] = t.value(); skin[1] = t.signature(); });
        return new Login(who, called, skin[0], skin[1], null);
    }

    static void left(UUID who) {
        Skins.left(who);
        Client c = BY_PLAYER.remove(who);
        if (c != null) { CLIENTS.remove(c.id); c.gone = true; c.close(); }
    }

    /** pkt.in / pkt.out: connection, player or null, bytes, state. Answer: true to keep, null to drop, or the packets to use instead. pkt.all: several packets out, one answer each. */
    private static final java.util.Set<String> SHOWN = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final boolean DEBUG = Boolean.getBoolean("nativehost.net") || new java.io.File(Main.pluginsDir, ".show-packets").exists();
    static Object packet(boolean in, List<Object> a) {
        long id = ((Number) a.get(0)).longValue();
        Client c = CLIENTS.get(id);
        if (a.get(1) != null) {
            UUID who = UUID.fromString((String) a.get(1));
            if (c == null || BY_PLAYER.get(who) != c) {
                NPlayer p = (NPlayer) Host.server.getPlayer(who);
                // Not known to plugins yet: the packets of the join itself.
                if (p == null) {
                    if (c == null) { c = new Client(id, new InetSocketAddress("127.0.0.1", 1)); CLIENTS.put(id, c); c.accept(); c.begin(who, (String) a.get(3)); }
                    BY_PLAYER.put(who, c);
                } else c = client(id, p);
            }
        } else if (c == null) {
            c = new Client(id, new InetSocketAddress("127.0.0.1", 1));
            CLIENTS.put(id, c);
            c.accept();
            c.begun = true;
            String state = (String) a.get(3);
            if (!state.equals("handshake")) c.pass(true, c.hello(((Number) a.get(4)).intValue(), state.equals("status") ? 1 : 2));
        }
        c.who = (String) a.get(1);
        if (a.get(2) instanceof List<?> several) {
            c.orderly = a.get(1) != null;
            List<Object> all = new ArrayList<>(several.size());
            for (Object x : several) all.add(answer(in, a, (byte[]) x, c.pass(in, seen(in, a, (byte[]) x))));
            return all;
        }
        byte[] b = (byte[]) a.get(2);
        return answer(in, a, b, c.pass(in, seen(in, a, b)));
    }
    /** What came out of the pipeline for one packet: what replaces it, and what a plugin says to the server in place of the client. */
    record Passed(boolean in, boolean early, List<byte[]> out, List<byte[]> answers) { Passed(boolean in, boolean early) { this(in, early, new ArrayList<>(1), new ArrayList<>(0)); } }

    /** Development: the order of the packets that count exchanges (an id and one number). */
    private static boolean small(String how, Object who, byte[] b) {
        if (b.length == 5) System.err.println("ping " + System.nanoTime() / 1000000 % 1000000 + " " + who + " " + how + " id " + b[0] + " " + ByteBuffer.wrap(b).getInt(1));
        // Where a player says it is, and where the server puts it.
        if (how.equals("in") && (b[0] == 30 || b[0] == 31)) { ByteBuffer x = ByteBuffer.wrap(b, 1, 24); System.err.println("at " + who + " " + (float) x.getDouble() + " " + (float) x.getDouble() + " " + (float) x.getDouble() + " " + (b[b.length - 1] & 1)); }
        if (how.equals("shown") && b[0] == 74) System.err.println("put " + who + " " + java.util.HexFormat.of().formatHex(b));
        return false;
    }
    private static byte[] seen(boolean in, List<Object> a, byte[] b) { return in || !Skins.any() || a.get(1) == null && !"play".equals(a.get(3)) ? b : Skins.change(b); }
    private static Object answer(boolean in, List<Object> a, byte[] b, Passed p) {
        List<byte[]> out = p.out;
        if (DEBUG) { small(in ? "in" : "shown", a.get(3), b); if (!in) for (byte[] x : out) small("  out", a.get(3), x); }
        if (DEBUG && !p.answers.isEmpty()) System.err.println("net answers " + p.answers.stream().map(x -> x[0] + " length " + x.length).toList());
        if (DEBUG && (a.get(1) == null || out.size() != 1 || out.get(0)[0] != b[0] || out.get(0).length != b.length)) System.err.println("net " + (in ? "in " : "out ") + a.get(3) + " id " + b[0] + " length " + b.length + " became " + out.size() + (in ? " " + out.stream().map(x -> java.util.HexFormat.of().formatHex(x, 0, Math.min(60, x.length))).toList() : ""));
        if (p.answers.isEmpty() && out.size() == 1 && java.util.Arrays.equals(out.get(0), b)) return true;
        if (p.answers.isEmpty()) return out.isEmpty() ? null : out;
        // An answer is a packet in a list of its own.
        List<Object> all = new ArrayList<>(out);
        for (byte[] x : p.answers) all.add(List.of(x));
        return all;
    }

    /** The same for a connection plugins know already, without a thread that waits. False: not such a one. */
    static boolean packet(boolean in, List<Object> a, int request, java.util.function.Consumer<Object> done) {
        Client c = CLIENTS.get(((Number) a.get(0)).longValue());
        if (c == null || !c.begun || c.who == null || !c.who.equals(a.get(1))) return false;
        c.eventLoop().execute(() -> {
            if (a.get(2) instanceof List<?> several) {
                c.orderly = true;
                List<Object> all = new ArrayList<>(several.size());
                for (Object x : several) all.add(c.look(in, a, (byte[]) x, request));
                done.accept(all);
            } else done.accept(c.look(in, a, (byte[]) a.get(2), request));
        });
        return true;
    }

    /** Bytes the server made, on their way through the pipeline. */
    record Raw(byte[] bytes) {}

    private abstract static class Base extends AbstractChannel {
        private final DefaultChannelConfig config = new DefaultChannelConfig(this);
        final SocketAddress local = new InetSocketAddress("0.0.0.0", Host.server.getPort());
        volatile boolean open = true;
        Base() { super(null); }
        @Override protected AbstractUnsafe newUnsafe() {
            return new AbstractUnsafe() { @Override public void connect(SocketAddress r, SocketAddress l, ChannelPromise p) { p.setFailure(new UnsupportedOperationException()); } };
        }
        @Override protected boolean isCompatible(EventLoop l) { return true; }
        @Override protected SocketAddress localAddress0() { return local; }
        @Override protected void doBind(SocketAddress a) {}
        @Override protected void doDisconnect() { doClose(); }
        @Override protected void doClose() { open = false; }
        @Override protected void doBeginRead() {}
        @Override public ChannelConfig config() { return config; }
        @Override public boolean isOpen() { return open; }
        @Override public boolean isActive() { return open; }
        @Override public ChannelMetadata metadata() { return new ChannelMetadata(false); }
    }

    private static final class Server extends AbstractServerChannel {
        private final DefaultChannelConfig config = new DefaultChannelConfig(this);
        private volatile boolean open = true;
        final int own;
        Server() {
            pipeline().addLast("ServerBootstrap$ServerBootstrapAcceptor#0", new ChannelInboundHandlerAdapter() {
                @Override public void channelRead(ChannelHandlerContext ctx, Object msg) { loop((Client) msg).register((Channel) msg); }
            });
            own = pipeline().names().size();
        }
        @Override protected boolean isCompatible(EventLoop l) { return true; }
        @Override protected SocketAddress localAddress0() { return new InetSocketAddress("0.0.0.0", Host.server.getPort()); }
        @Override protected void doBind(SocketAddress a) {}
        @Override protected void doClose() { open = false; }
        @Override protected void doBeginRead() {}
        @Override public ChannelConfig config() { return config; }
        @Override public boolean isOpen() { return open; }
        @Override public boolean isActive() { return open; }
    }

    static final class Client extends Base {
        final long id;
        final Connection connection;
        private final InetSocketAddress remote;
        ServerPlayer handle;
        /** The player, once its packets come here. */
        volatile String who;
        volatile boolean begun;
        boolean gone;
        int own;
        /** The server shows several packets at once, and so can say when the turn of a write has come. */
        volatile boolean orderly;
        /** Writes from other threads whose turn has not come: plugins look at them after what the server sent before them. */
        private final java.util.ArrayDeque<Late> late = new java.util.ArrayDeque<>();
        private int marks;
        private static final class Late { int mark; long told; final List<Runnable> writes = new ArrayList<>(1); }

        /** Puts a mark among the packets of the server; the write is done when it comes by. False: at once. */
        boolean defer(Runnable write) {
            if (!orderly || gone) return false;
            synchronized (late) {
                Late last = late.peekLast();
                // Nothing said to the server since the last one: the same place.
                if (last != null && last.told == Host.rpc.told.get()) { last.writes.add(write); return true; }
                Late l = new Late();
                l.mark = ++marks;
                l.writes.add(write);
                late.add(l);
                long before = Host.rpc.told.get();
                Host.cast("c.mark", id, l.mark);
                l.told = Host.rpc.told.get() == before + 1 ? before + 1 : -1;
                int n = l.mark;
                eventLoop().schedule(() -> { List<Runnable> w = until(n); if (!w.isEmpty()) late(w); }, 3, java.util.concurrent.TimeUnit.SECONDS);
            }
            return true;
        }
        /** The writes up to this mark. */
        private List<Runnable> until(int mark) {
            List<Runnable> all = new ArrayList<>(2);
            synchronized (late) { while (!late.isEmpty() && late.peek().mark - mark <= 0) all.addAll(late.poll().writes); }
            return all;
        }

        /** Packets that came out of the pipeline while one goes through; null otherwise. Loop thread only. */
        private Passed out;

        Client(long id, InetSocketAddress remote) {
            this.id = id;
            this.remote = remote;
            connection = new Connection(this, remote);
            MinecraftServer.getServer().getConnection().getConnections().add(connection);
            // Names and order of the original server. The bytes come in without length and compression.
            pipeline().addLast("timeout", new ChannelInboundHandlerAdapter())
                .addLast("splitter", new ChannelInboundHandlerAdapter())
                .addLast("decoder", new MessageToMessageDecoder<ByteBuf>() {
                    @Override protected void decode(ChannelHandlerContext ctx, ByteBuf b, List<Object> to) { 
                        if (out != null && out.early) (out.in ? out.out : out.answers).add(bytes(b));
                        // Of a player in game the server takes one packet for one: the others follow.
                        else if (out != null && out.in && out.out.isEmpty()) out.out.add(bytes(b));
                        else if (!gone) {
                            if (DEBUG) System.err.println("net to the server " + java.util.HexFormat.of().formatHex(bytes(b)));
                            Host.cast("c.receive", id, bytes(b));
                        }
                    }
                })
                .addLast("prepender", new ChannelOutboundHandlerAdapter())
                .addLast("encoder", new MessageToMessageEncoder<Raw>() {
                    @Override protected void encode(ChannelHandlerContext ctx, Raw r, List<Object> to) { to.add(Unpooled.wrappedBuffer(r.bytes)); }
                })
                .addLast("packet_handler", connection);
        }

        @Override protected SocketAddress remoteAddress0() { return remote; }

        /** Shows the new connection to the plugins, in the same order as the original server. */
        void accept() {
            server.pipeline().fireChannelRead(this);
            try {
                // It gets its own loop from the one of the server: nothing goes through before that.
                loop().submit(() -> {}).get();
                loop(this).submit(() -> {
                    own = pipeline().names().size();
                    // Handlers of plugins themselves are not counted as ours.
                    for (String n : pipeline().names()) if (!List.of("timeout", "splitter", "decoder", "prepender", "encoder", "packet_handler").contains(n) && !n.startsWith("DefaultChannelPipeline")) own--;
                    ChannelInitializeListenerHolder.callListeners(this);
                }).get();
            } catch (Exception e) {
                Main.log.log(java.util.logging.Level.SEVERE, "connection", e);
            }
        }

        /** First packet of every client, which the server keeps for itself. */
        byte[] hello(int protocol, int next) { return bytes(str(varint(varint(Unpooled.buffer(), 0), protocol), "localhost").writeShort(Host.server.getPort()).writeByte(next)); }

        /** Handshake and login of a client that speaks the version of the server: that part is not shown by the server. */
        void begin(UUID who, String name) {
            begun = true;
            ByteBuf b = Unpooled.buffer();
            pass(true, hello(PROTOCOL, 2));
            pass(true, bytes(uuid(str(varint(b, 0), name), who)));
            b.clear();
            // Id, name, no properties, session, options.
            pass(false, bytes(uuid(varint(str(uuid(varint(b, 2), who), name), 0), UUID.randomUUID()).writeByte(0)));
            pass(true, new byte[]{3});
            pass(false, new byte[]{3});
            pass(true, new byte[]{3});
        }

        /** On the loop of this connection: the answer for one packet. */
        Object look(boolean in, List<Object> a, byte[] b, int request) {
            try { return answer(in, a, b, go(in, seen(in, a, b), request)); }
            catch (Throwable t) { Main.log.log(java.util.logging.Level.WARNING, "A packet was not shown to plugins", t); return true; }
        }

        /** On the loop of this connection. */
        Passed go(boolean in, byte[] b, Integer request) {
            Passed had = out;
            try { return start(in, b, request); } finally { out = had; }
        }
        private Passed start(boolean in, byte[] b, Integer request) {
            Passed mine = out = new Passed(in, who == null);
            Integer was = Rpc.ANSWERING.get();
            Rpc.ANSWERING.set(request);
            try {
                int mark = in ? 0 : mark(b);
                if (mark != 0) until(mark).forEach(Runnable::run);
                else if (in) pipeline().fireChannelRead(Unpooled.wrappedBuffer(b));
                else {
                    Throwable t = pipeline().writeAndFlush(new Raw(b)).cause();
                    // The player must still get what a plugin failed to look at.
                    if (t != null && !cancelled(t)) {
                        if (SHOWN.add(String.valueOf(t))) Main.log.log(java.util.logging.Level.WARNING, "A plugin could not handle a packet", t);
                        if (mine.out.isEmpty()) mine.out.add(b);
                    }
                }
            } finally {
                Rpc.ANSWERING.set(was);
            }
            return mine;
        }

        Passed pass(boolean in, byte[] b) {
            Integer request = Rpc.ANSWERING.get();
            try {
                if (eventLoop().inEventLoop()) return go(in, b, request);
                // Plugins also answer a little later, with a task on the same loop, which may add one more.
                var all = new java.util.concurrent.CompletableFuture<Passed>();
                eventLoop().execute(() -> {
                    Passed p = start(in, b, request);
                    eventLoop().execute(() -> eventLoop().execute(() -> { if (out == p) out = null; all.complete(p); }));
                });
                return all.get(handle == null ? 15 : 3, java.util.concurrent.TimeUnit.SECONDS); // the first client of an older version waits for its tables
            } catch (Exception e) {
                Main.log.log(java.util.logging.Level.WARNING, "A packet was not shown to plugins", e);
                return new Passed(in, true, List.of(b), List.of());
            }
        }

        @Override protected void doWrite(ChannelOutboundBuffer in) {
            for (Object m; (m = in.current()) != null; in.remove()) {
                if (!(m instanceof ByteBuf b)) continue;
                byte[] x = bytes(b);
                if (out != null && !out.in) out.out.add(x);
                else if (DEBUG) {
                    small(LATE.get() == null ? "first" : "last", who, x);
                    System.err.println("net " + (LATE.get() == null ? "first " : "last ") + who + " id " + x[0] + " length " + x.length);
                }
                if (out == null || out.in) if (!gone) Host.cast(LATE.get() == null ? "c.first" : "c.send", id, x);
            }
        }
        @Override protected Object filterOutboundMessage(Object m) {
            if (m instanceof ByteBuf) return m;
            ReferenceCountUtil.release(m);
            throw new UnsupportedOperationException("unsupported message " + m.getClass().getName());
        }
        @Override protected void doClose() {
            super.doClose();
            MinecraftServer.getServer().getConnection().getConnections().remove(connection);
            if (!gone) { gone = true; Host.cast("c.close", id); }
        }
    }

    /** Plugins that translate for other versions drop a packet with an exception made for that. */
    private static boolean cancelled(Throwable t) {
        for (; t != null; t = t.getCause()) for (Class<?> c = t.getClass(); c != null; c = c.getSuperclass()) if (c.getSimpleName().startsWith("Cancel") && c != java.util.concurrent.CancellationException.class) return true;
        return false;
    }

    private static final byte[] MARK = "\7pb:late".getBytes(StandardCharsets.UTF_8);
    /** The number in one of our marks, which the server sends as a message of a plugin; 0: another packet. */
    private static int mark(byte[] b) {
        int at = b.length - MARK.length - 4;
        return (at == 1 || at == 2) && java.util.Arrays.equals(b, at, at + MARK.length, MARK, 0, MARK.length) ? ByteBuffer.wrap(b).getInt(b.length - 4) : 0;
    }

    static byte[] bytes(ByteBuf b) { byte[] x = new byte[b.readableBytes()]; b.getBytes(b.readerIndex(), x); return x; }
    static ByteBuf varint(ByteBuf b, int v) { while ((v & ~127) != 0) { b.writeByte(v & 127 | 128); v >>>= 7; } return b.writeByte(v); }
    static ByteBuf str(ByteBuf b, String s) { byte[] x = s.getBytes(StandardCharsets.UTF_8); return varint(b, x.length).writeBytes(x); }
    static ByteBuf uuid(ByteBuf b, UUID u) { return b.writeLong(u.getMostSignificantBits()).writeLong(u.getLeastSignificantBits()); }
}
