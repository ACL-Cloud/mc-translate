package nativehost;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Link with the game server. Frame: length, kind, id, parent id, operation, tagged values.
 * While the main thread waits for an answer it keeps serving requests, because an operation
 * (a teleport) can make the server raise an event that needs an answer first.
 */
public final class Rpc {
    static final byte CALL = 1, CAST = 2, RESULT = 3, ERROR = 4;

    public interface Handler { Object handle(String op, List<Object> args) throws Throwable; }

    record Frame(byte kind, int id, int parent, String op, List<Object> args) {}

    private final SocketChannel channel;
    private final DataInputStream in;
    private final Object writeLock = new Object();
    private final AtomicInteger ids = new AtomicInteger();
    private final ConcurrentHashMap<Integer, CompletableFuture<Frame>> waiting = new ConcurrentHashMap<>();
    private final LinkedBlockingDeque<Frame> inbox = new LinkedBlockingDeque<>();
    private final ArrayDeque<Integer> serving = new ArrayDeque<>();
    /** Answers to an outer request, received while serving an inner one (main thread only). */
    private final java.util.HashMap<Integer, Frame> early = new java.util.HashMap<>();
    private final Handler handler;
    private Thread main;

    public Rpc(String path, Handler handler) throws IOException {
        channel = SocketChannel.open(StandardProtocolFamily.UNIX);
        channel.connect(UnixDomainSocketAddress.of(path));
        in = new DataInputStream(new BufferedInputStream(Channels.newInputStream(channel), 1 << 16));
        this.handler = handler;
    }

    public void start() {
        main = Thread.currentThread();
        Thread t = new Thread(this::readLoop, "host-link");
        t.setDaemon(true);
        t.start();
        Thread w = new Thread(this::watch, "host-watch");
        w.setDaemon(true);
        w.start();
    }

    private volatile long busySince;

    /** Shows what holds the plugins when one answer takes more than 3 s, like the original server does. */
    private void watch() {
        long shown = 0;
        while (true) {
            try { Thread.sleep(500); } catch (InterruptedException e) { return; }
            long since = busySince;
            if (since == 0 || since == shown || System.nanoTime() - since < 3_000_000_000L) continue;
            shown = since;
            StringBuilder b = new StringBuilder("Plugins have not answered for 3 seconds, they are at:");
            for (StackTraceElement e : main.getStackTrace()) b.append("\n\tat ").append(e);
            Main.log.warning(b.toString());
        }
    }

    private void readLoop() {
        try {
            while (true) {
                in.readInt();
                byte kind = in.readByte();
                int id = in.readInt(), parent = in.readInt();
                String op = str();
                int n = in.readInt();
                List<Object> args = new ArrayList<>(n);
                for (int i = 0; i < n; i++) args.add(value());
                Frame f = new Frame(kind, id, parent, op, args);
                if (kind == RESULT || kind == ERROR) {
                    CompletableFuture<Frame> w = waiting.remove(id);
                    if (w != null) w.complete(f);
                    else inbox.put(f);
                } else if (op.equals("generate")) {
                    Generation.request(id,Convert.i(args.get(0)),Convert.i(args.get(1)),Convert.i(args.get(2)),29500)
                        .thenAccept(answer -> send(RESULT,id,0,"",java.util.Collections.singletonList(answer)));
                } else if (op.startsWith("pkt.") && Net.packet(op.equals("pkt.in"), args, id, answer -> send(RESULT, id, 0, "", java.util.Collections.singletonList(answer)))) {
                } else if (op.startsWith("pkt.") || op.equals("event") && ASYNC.contains(args.get(0))) PACKETS.execute(() -> packet(f));
                else inbox.put(f);
            }
        } catch (Throwable e) {
            // The server is gone: nothing left to serve.
            Runtime.getRuntime().halt(0);
        }
    }

    /** Events Paper fires outside the main thread. */
    private static final java.util.Set<Object> ASYNC = java.util.Set.of("async-player-pre-login", "server-list-ping");
    /** Packets do not wait for the plugin main thread: it may itself wait for something that sends packets. */
    private static final java.util.concurrent.ExecutorService PACKETS = java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "host-packets"); t.setDaemon(true); return t; });
    /** Request a thread other than the main one is answering. */
    static final ThreadLocal<Integer> ANSWERING = new ThreadLocal<>();

    private void packet(Frame f) {
        Object out;
        ANSWERING.set(f.id);
        try {
            out = f.op.equals("event") ? Events.handle((String) f.args.get(0), Convert.list(f.args.get(1))) : Net.packet(f.op.equals("pkt.in"), f.args);
        } catch (Throwable t) {
            Main.log.log(java.util.logging.Level.SEVERE, "Error while handling " + f.op, t);
            out = f.op.equals("event") ? null : true;
        } finally {
            ANSWERING.remove();
        }
        send(RESULT, f.id, 0, "", java.util.Collections.singletonList(out));
    }

    /** Main loop: serves the server until it asks to stop. */
    public void serve() throws InterruptedException {
        while (!stopped) dispatch(inbox.take());
    }

    volatile boolean stopped;

    private void dispatch(Frame f) {
        if (f.kind == RESULT || f.kind == ERROR) return;
        if (serving.isEmpty()) busySince = System.nanoTime();
        serving.push(f.id);
        Object out = null;
        String error = null;
        try {
            try { out = handler.handle(f.op, f.args); }
            finally { NEntityLink.flush(); }
        } catch (Throwable t) {
            Main.log.log(java.util.logging.Level.SEVERE, "Error while handling " + f.op, t);
            error = t.toString();
        } finally {
            if (TRACE && !f.op.equals("tick")) System.err.println(f.op + " " + f.args + " -> " + out);
            serving.pop();
            if (serving.isEmpty()) busySince = 0;
        }
        if (f.kind == CALL) {
            if (error != null) send(ERROR, f.id, 0, error, List.of());
            else send(RESULT, f.id, 0, "", java.util.Collections.singletonList(out));
        }
    }

    /** Development: shows what the plugins ask. */
    private static final boolean TRACE = System.getProperty("nativehost.trace") != null;

    public void cast(String op, Object... args) {
        if (TRACE) System.err.println("cast " + op + " " + java.util.Arrays.asList(args));
        send(CAST, 0, parent(), op, java.util.Arrays.asList(args));
    }

    private int parent() {
        Integer a = ANSWERING.get();
        if (a != null) return a;
        return Thread.currentThread() == main && !serving.isEmpty() ? serving.peek() : 0;
    }

    /** Asks the server and waits for the answer (60 s at most: a chunk to generate takes long on a small server). */
    public Object call(String op, Object... args) {
        if (TRACE) System.err.println("call " + op + " " + java.util.Arrays.asList(args));
        int id = ids.incrementAndGet();
        boolean onMain = Thread.currentThread() == main;
        Frame r = null;
        try {
            if (!onMain) {
                CompletableFuture<Frame> w = new CompletableFuture<>();
                waiting.put(id, w);
                send(CALL, id, parent(), op, java.util.Arrays.asList(args));
                r = w.get(60, TimeUnit.SECONDS);
            } else {
                send(CALL, id, parent(), op, java.util.Arrays.asList(args));
                ArrayDeque<Frame> later = null;
                long end = System.nanoTime() + 60_000_000_000L;
                // What the operation itself causes is handled now. Anything else waits for its turn, as plugins expect,
                // unless the operation takes long: the server may need that answer to get on with it.
                long patience = System.nanoTime() + 10_000_000L;
                while (r == null && (r = early.remove(id)) == null) {
                    long now = System.nanoTime();
                    if (later != null && now >= patience) { dispatch(later.poll()); if (later.isEmpty()) later = null; continue; }
                    Frame f = inbox.poll((later == null ? end : patience) - now, TimeUnit.NANOSECONDS);
                    if (f == null) { if (later == null) break; else continue; }
                    if (f.kind == RESULT || f.kind == ERROR) {
                        if (f.id == id) r = f;
                        else early.put(f.id, f);
                    } else if (f.kind == CALL && f.parent == id) { dispatch(f); patience = System.nanoTime() + 10_000_000L; }
                    else {
                        if (later == null) later = new ArrayDeque<>();
                        later.add(f);
                    }
                }
                if (later != null) while (!later.isEmpty()) inbox.addFirst(later.pollLast());
            }
        } catch (Exception e) {
            throw new IllegalStateException("No answer from the server for " + op, e);
        } finally {
            if (onMain && serving.isEmpty()) early.clear();
        }
        if (r == null) throw new IllegalStateException("No answer from the server for " + op);
        if (r.kind == ERROR) throw new IllegalStateException(op + ": " + r.op);
        return r.args.isEmpty() ? null : r.args.get(0);
    }

    /** Everything told to the server so far, answers included. */
    final java.util.concurrent.atomic.AtomicLong told = new java.util.concurrent.atomic.AtomicLong();
    private void send(byte kind, int id, int parent, String op, List<?> args) {
        told.incrementAndGet();
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeInt(0);
            o.writeByte(kind);
            o.writeInt(id);
            o.writeInt(parent);
            str(o, op);
            o.writeInt(args.size());
            for (Object a : args) value(o, a);
            byte[] b = bytes.toByteArray();
            ByteBuffer buf = ByteBuffer.wrap(b).putInt(0, b.length - 4);
            synchronized (writeLock) {
                while (buf.hasRemaining()) channel.write(buf);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Link with the server lost", e);
        }
    }

    private String str() throws IOException { return new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8); }

    private static void str(DataOutputStream o, String s) throws IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        o.writeInt(b.length);
        o.write(b);
    }

    private Object value() throws IOException {
        byte t = in.readByte();
        return switch (t) {
            case 0 -> null;
            case 1 -> in.readByte() != 0;
            case 2 -> in.readLong();
            case 3 -> in.readDouble();
            case 4 -> str();
            case 6 -> { byte[] b = new byte[in.readInt()]; in.readFully(b); yield b; }
            case 5 -> {
                int n = in.readInt();
                List<Object> l = new ArrayList<>(n);
                for (int i = 0; i < n; i++) l.add(value());
                yield l;
            }
            default -> throw new IOException("bad tag " + t);
        };
    }

    private static void value(DataOutputStream o, Object v) throws IOException {
        switch (v) {
            case null -> o.writeByte(0);
            case Boolean b -> { o.writeByte(1); o.writeByte(b ? 1 : 0); }
            case Double d -> { o.writeByte(3); o.writeDouble(d); }
            case Float d -> { o.writeByte(3); o.writeDouble(d); }
            case Number n -> { o.writeByte(2); o.writeLong(n.longValue()); }
            case String s -> { o.writeByte(4); str(o, s); }
            case byte[] b -> { o.writeByte(6); o.writeInt(b.length); o.write(b); }
            case UUID u -> { o.writeByte(4); str(o, u.toString()); }
            case List<?> l -> {
                o.writeByte(5);
                o.writeInt(l.size());
                for (Object x : l) value(o, x);
            }
            default -> throw new IOException("cannot send " + v.getClass());
        }
    }
}
