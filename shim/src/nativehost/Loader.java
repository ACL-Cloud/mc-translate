package nativehost;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLStreamHandlerFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;

/**
 * Stands for the class loaders plugins create. The classes of the jars they add were compiled in this program ahead of time;
 * the jars are only read for their other files. In a rehearsal (property nativehost.capture) the added jars are kept for the build.
 */
public class Loader extends URLClassLoader {
    static final String CAPTURE = System.getProperty("nativehost.capture");
    PluginLoading.Unit unit;

    public Loader(URL[] urls, ClassLoader parent) { super(urls, parent); start(parent, urls); }
    public Loader(URL[] urls) { super(urls); start(null, urls); }
    public Loader(String name, URL[] urls, ClassLoader parent) { super(name, urls, parent); start(parent, urls); }
    public Loader(URL[] urls, ClassLoader parent, URLStreamHandlerFactory f) { super(urls, parent, f); start(parent, urls); }
    public Loader(String name, URL[] urls, ClassLoader parent, URLStreamHandlerFactory f) { super(name, urls, parent, f); start(parent, urls); }

    public static URLClassLoader newInstance(URL[] urls, ClassLoader parent) { return new Loader(urls, parent); }
    public static URLClassLoader newInstance(URL[] urls) { return new Loader(urls); }

    private void start(ClassLoader parent, URL[] urls) {
        for (ClassLoader l = parent; l != null && unit == null; l = l.getParent()) if (l instanceof Loader x) unit = x.unit;
        if (unit == null && !(this instanceof PluginLoading.Unit)) unit = PluginLoading.caller();
        if (urls != null) for (URL u : urls) capture(u);
        if (unit != null && unit != this) unit.inner.add(this);
    }

    @Override protected void addURL(URL u) { capture(u); super.addURL(u); }

    /** Jars plugins put in without asking the loader. */
    void keep() { for (URL u : getURLs()) if (kept.add(u.toString())) capture(u); }
    private final java.util.Set<String> kept = new java.util.HashSet<>();

    private void capture(URL u) {
        if (CAPTURE == null || unit == null || u == null || this instanceof PluginLoading.Unit && u.getPath().equals(unit.jar.toURI().getPath())) return;
        try {
            Path dir = Path.of(CAPTURE, unit.key);
            if (u.getProtocol().equals("file")) {
                Path from = Path.of(u.toURI());
                if (!Files.isRegularFile(from) || from.toString().contains("/.translated/files/")) return;
            }
            byte[] b;
            try (InputStream in = u.openStream()) { b = in.readAllBytes(); }
            Loading.keep(dir.resolve(Loading.sum(b) + ".jar"), b);
        } catch (Exception e) {
            System.err.println("capture " + u + ": " + e);
        }
    }

    @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
        Class<?> c = unit == null ? null : unit.compiled(name);
        if (c != null) return c;
        // The copy of the server is the one that was compiled, also for loaders that look at their own jars first.
        if (Loader.class.getResource("/" + name.replace('.', '/') + ".class") != null || CAPTURE == null) return PluginLoading.present(Class.forName(name, false, Loader.class.getClassLoader()));
        return super.findClass(name);
    }

    @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        Class<?> c = unit == null ? null : unit.compiled(name);
        return c != null ? c : PluginLoading.present(super.loadClass(name, resolve));
    }

    boolean holds(String name) { return super.findResource(name.replace('.', '/') + ".class") != null; }

    @Override public Enumeration<URL> findResources(String name) throws IOException { return super.findResources(name); }
}
