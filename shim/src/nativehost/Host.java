package nativehost;

/** The one server this program talks to. */
public final class Host {
    static Rpc rpc;
    public static NServer server;

    private Host() {}

    public static Object call(String op, Object... a) { return rpc.call(op, a); }
    public static void cast(String op, Object... a) { rpc.cast(op, a); }
}
