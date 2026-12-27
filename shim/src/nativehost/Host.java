package nativehost;

/** The one server this program talks to. */
public final class Host {
    static Rpc rpc;
    public static NServer server;

    private Host() {}

    public static Object call(String op, Object... a) { NEntityLink.before(op); return rpc.call(op, a); }
    private static final java.util.Queue<Runnable> LATER = new java.util.concurrent.ConcurrentLinkedQueue<>();
    /** Runs this on the plugin main thread once the server is done with what it is doing. */
    static void later(Runnable r) { LATER.add(r); }
    static void runLater() { for (Runnable r; (r = LATER.poll()) != null; ) r.run(); }
    public static void cast(String op, Object... a) { NEntityLink.before(op); rpc.cast(op, a); }
}
