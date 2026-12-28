package nativehost;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.invoke.MethodHandles;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.security.ProtectionDomain;
import java.security.cert.Certificate;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** What plugin code calls instead of the methods of Class and ClassLoader that depend on where a class was loaded from. */
public final class Loading {
    private static final Map<PluginLoading.Unit, ProtectionDomain> DOMAINS = new ConcurrentHashMap<>();
    private Loading() {}

    public static ClassLoader getClassLoader(Class<?> c) {
        PluginLoading.Unit u = PluginLoading.owner(c);
        return u != null ? within(c, u) : c.getClassLoader();
    }

    /** The loader the class would have on a normal server: the plugin's, or one the plugin made for a jar of its own. */
    private static Loader within(Class<?> c, PluginLoading.Unit u) {
        if (u.inner.isEmpty()) return u;
        return u.loaders.computeIfAbsent(c, x -> {
            while (x.isArray()) x = x.getComponentType();
            String n = u.original(x.getName());
            if (u.holds(n)) return u;
            for (Loader l : u.inner) if (l.holds(n)) return l;
            return u;
        });
    }

    private static String resolve(Class<?> c, String name, PluginLoading.Unit u) {
        if (name.startsWith("/")) return name.substring(1);
        while (c.isArray()) c = c.getComponentType();
        String n = u.original(c.getName());
        int i = n.lastIndexOf('.');
        return i < 0 ? name : n.substring(0, i).replace('.', '/') + "/" + name;
    }

    public static URL getResource(Class<?> c, String name) {
        PluginLoading.Unit u = PluginLoading.owner(c);
        return u == null ? c.getResource(name) : within(c, u).getResource(resolve(c, name, u));
    }

    public static InputStream getResourceAsStream(Class<?> c, String name) {
        PluginLoading.Unit u = PluginLoading.owner(c);
        return u == null ? c.getResourceAsStream(name) : within(c, u).getResourceAsStream(resolve(c, name, u));
    }

    public static ProtectionDomain getProtectionDomain(Class<?> c) {
        PluginLoading.Unit u = PluginLoading.owner(c);
        if (u == null) return c.getProtectionDomain();
        return DOMAINS.computeIfAbsent(u, x -> {
            try {
                return new ProtectionDomain(new CodeSource(x.jar.toURI().toURL(), (Certificate[]) null), null, x, null);
            } catch (MalformedURLException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    public static Class<?> forName(String name, Class<?> from) throws ClassNotFoundException {
        PluginLoading.Unit u = PluginLoading.owner(from);
        return forName(name, true, u != null ? within(from, u) : from.getClassLoader());
    }

    public static Class<?> forName(String name, boolean init, ClassLoader l) throws ClassNotFoundException {
        if (l instanceof Loader x && x.unit != null && name != null && !name.startsWith("[")) {
            String n = x.unit.image(name);
            if (n != null) return Class.forName(n, init, Loading.class.getClassLoader());
        }
        return PluginLoading.present(Class.forName(name, init, l));
    }

    public static java.util.ResourceBundle getBundle(String name, Class<?> c) { return bundle(name, java.util.Locale.getDefault(), getClassLoader(c), null); }
    public static java.util.ResourceBundle getBundle(String name, java.util.Locale l, Class<?> c) { return bundle(name, l, getClassLoader(c), null); }
    public static java.util.ResourceBundle getBundle(String name, java.util.ResourceBundle.Control k, Class<?> c) { return bundle(name, java.util.Locale.getDefault(), getClassLoader(c), k); }
    public static java.util.ResourceBundle getBundle(String name, java.util.Locale l, java.util.ResourceBundle.Control k, Class<?> c) { return bundle(name, l, getClassLoader(c), k); }
    public static java.util.ResourceBundle getBundle(String name, java.util.Locale l, ClassLoader from) { return bundle(name, l, from, null); }
    public static java.util.ResourceBundle getBundle(String name, java.util.Locale l, ClassLoader from, java.util.ResourceBundle.Control k) { return bundle(name, l, from, k); }

    private static final java.util.Set<Class<?>> READY = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** The constants of an interface, before its first default method runs. */
    public static void ready(Class<?> c) {
        if (READY.contains(c)) return;
        try { java.lang.invoke.MethodHandles.privateLookupIn(c, java.lang.invoke.MethodHandles.lookup()).ensureInitialized(c); READY.add(c); }
        catch (IllegalAccessException e) { throw new IllegalStateException(e); }
    }

    /** All compiled classes share one loader, which has to be the one named. */
    public static Object newProxyInstance(ClassLoader l, Class<?>[] of, java.lang.reflect.InvocationHandler h) {
        if (l == null || l instanceof Loader) l = Loading.class.getClassLoader();
        Object made = java.lang.reflect.Proxy.newProxyInstance(l, of, h);
        // A compiled program forgets that the module of such classes sees the plugin's interfaces: their default methods could not be called.
        Module m = made.getClass().getModule();
        if (m.isNamed() && !m.canRead(Loading.class.getModule())) try {
            java.lang.reflect.Method see = Module.class.getDeclaredMethod("implAddReadsAllUnnamed"); see.setAccessible(true); see.invoke(m);
        } catch (ReflectiveOperationException | RuntimeException e) { System.err.println("Default methods of " + java.util.Arrays.toString(of) + ": " + e); }
        return made;
    }

    private static final class Bundle extends java.util.PropertyResourceBundle {
        private final java.util.Locale locale;
        Bundle(java.io.Reader r, java.util.Locale l, java.util.ResourceBundle parent) throws IOException { super(r); locale = l; if (parent != null) setParent(parent); }
        @Override public java.util.Locale getLocale() { return locale; }
    }

    /** A bundle the plugin made, then the more general one. Only the platform can link the two directly. */
    private static final class Chain extends java.util.ResourceBundle {
        private final java.util.ResourceBundle own;
        Chain(java.util.ResourceBundle own, java.util.ResourceBundle parent) { this.own = own; setParent(parent); }
        @Override protected Object handleGetObject(String k) { return own.containsKey(k) ? own.getObject(k) : null; }
        @Override public java.util.Enumeration<String> getKeys() {
            java.util.Set<String> k = new java.util.HashSet<>(own.keySet());
            k.addAll(parent.keySet());
            return java.util.Collections.enumeration(k);
        }
        @Override public java.util.Locale getLocale() { return own.getLocale(); }
    }

    /** Language files, looked up in the order of the platform. A compiled program only knows those listed when it was built. */
    private static java.util.ResourceBundle bundle(String name, java.util.Locale wanted, ClassLoader from, java.util.ResourceBundle.Control k) {
        java.util.ResourceBundle.Control c = k != null ? k : java.util.ResourceBundle.Control.getControl(java.util.ResourceBundle.Control.FORMAT_DEFAULT);
        for (java.util.Locale l = wanted; l != null; l = c.getFallbackLocale(name, l)) {
            java.util.ResourceBundle b = null;
            for (java.util.Locale x : c.getCandidateLocales(name, l).reversed()) {
                if (x.equals(java.util.Locale.ROOT) && b == null && !l.equals(java.util.Locale.getDefault()) && c.getFallbackLocale(name, l) != null) break;
                String n = c.toBundleName(name, x);
                try {
                    if (k != null && k.getClass() != java.util.ResourceBundle.Control.class) {
                        // Set through its own method: it may read files outside of the jar.
                        java.util.ResourceBundle own = k.newBundle(name, x, "java.properties", from, false);
                        if (own != null) { b = b == null ? own : new Chain(own, b); continue; }
                    }
                    try (InputStream in = from.getResourceAsStream(n.replace('.', '/') + ".properties")) {
                        if (in != null) { b = new Bundle(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8), x, b); continue; }
                    }
                    if (from instanceof Loader o && o.unit != null && o.unit.image(n) != null) b = (java.util.ResourceBundle) o.unit.make(n);
                } catch (Exception e) {
                    throw new java.util.MissingResourceException(e.toString(), name, "");
                }
            }
            if (b != null) return b;
        }
        try {
            return java.util.ResourceBundle.getBundle(name, wanted, from);
        } catch (java.util.MissingResourceException e) {
            throw new java.util.MissingResourceException("Can't find bundle for base name " + name + ", locale " + wanted, name, "");
        }
    }

    // ---- classes made while running: compiled ahead from what a rehearsal saw

    static String sum(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(b));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static synchronized void keep(Path to, byte[] b) throws IOException {
        if (Files.exists(to)) return;
        Files.createDirectories(to.getParent());
        Path t = Files.createTempFile(to.getParent(), "new", null);
        try { Files.setPosixFilePermissions(t, java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--")); } catch (UnsupportedOperationException e) {} // read by the builder, another user
        Files.write(t, b);
        Files.move(t, to, StandardCopyOption.ATOMIC_MOVE);
    }

    private static Class<?> made(byte[] b, PluginLoading.Unit u) {
        String sum = sum(b);
        try (InputStream in = Loading.class.getResourceAsStream("/nativehost-made/" + sum)) {
            if (in != null) return Class.forName(new String(in.readAllBytes()).trim());
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
        if (Loader.CAPTURE != null && u != null) {
            try {
                keep(Path.of(Loader.CAPTURE, u.key, sum + ".class"), b);
            } catch (IOException e) {
                System.err.println("capture: " + e);
            }
        }
        return null;
    }

    private static java.lang.reflect.Method define;

    public static Class<?> defineClass(ClassLoader l, String name, byte[] b, int off, int len) {
        b = java.util.Arrays.copyOfRange(b, off, off + len);
        PluginLoading.Unit u = l instanceof Loader x ? x.unit : null;
        if (u == null) u = PluginLoading.caller();
        Class<?> c = made(b, u);
        if (c == null && name != null && u != null) c = u.compiled(name.replace('/', '.'));
        if (c != null) return c;
        if (Loader.CAPTURE == null) throw new UnsupportedOperationException("The class " + name + " is made while running and was not seen when this plugin was prepared");
        try {
            synchronized (Loading.class) {
                if (define == null) {
                    define = ClassLoader.class.getDeclaredMethod("defineClass", String.class, byte[].class, int.class, int.class);
                    define.setAccessible(true);
                }
            }
            return (Class<?>) define.invoke(l, name, b, 0, b.length);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof Error x) throw x;
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Class<?> defineClass(MethodHandles.Lookup l, byte[] b) throws IllegalAccessException {
        Class<?> c = made(b, PluginLoading.owner(l.lookupClass()));
        if (c != null) return c;
        if (Loader.CAPTURE == null) throw new UnsupportedOperationException("A class is made while running by " + l.lookupClass().getName() + " and was not seen when this plugin was prepared");
        return l.defineClass(b);
    }

    public static MethodHandles.Lookup defineHiddenClass(MethodHandles.Lookup l, byte[] b, boolean init, MethodHandles.Lookup.ClassOption... o) throws IllegalAccessException {
        Class<?> c = made(b, PluginLoading.owner(l.lookupClass()));
        if (c != null) return MethodHandles.privateLookupIn(c, l);
        if (Loader.CAPTURE == null) throw new UnsupportedOperationException("A class is made while running by " + l.lookupClass().getName() + " and was not seen when this plugin was prepared");
        return l.defineHiddenClass(b, init, o);
    }
}
