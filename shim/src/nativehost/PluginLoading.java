package nativehost;

import com.destroystokyo.paper.utils.PaperPluginLogger;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.bukkit.Server;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;

/** Creates plugins whose classes are already compiled in this program; resources still come from the original jar. */
public final class PluginLoading {
    private static final Map<String, Unit> CLASS_OWNER = new HashMap<>();
    private static Unit current;

    private PluginLoading() {}

    /** One plugin jar: its description, its files and the plugin object once created. */
    public static final class Unit extends Loader implements ConfiguredPluginClassLoader {
        final File jar;
        final File dataFolder;
        final String key;
        final Server server;
        final ZipFile zip;
        public final PluginDescriptionFile description;
        final PaperYml paper;
        JavaPlugin plugin;
        /** Name in the jar -> name in this program, and back for the renamed ones. */
        private final Map<String, String> names = new HashMap<>();
        private final Map<String, String> originals = new HashMap<>();

        public Unit(Server server, File jar, File pluginsDir) throws Exception {
            super(new URL[0], PluginLoading.class.getClassLoader());
            this.unit = this;
            this.server = server;
            this.jar = jar;
            this.zip = new ZipFile(jar);
            super.addURL(jar.toURI().toURL());
            ZipEntry yml = zip.getEntry("paper-plugin.yml");
            if (yml != null) {
                try (InputStream in = zip.getInputStream(yml)) { this.paper = new PaperYml(in); }
                this.description = paper.description;
            } else {
                this.paper = null;
                yml = zip.getEntry("plugin.yml");
                if (yml == null) throw new IOException("plugin.yml not found in " + jar.getName());
                try (InputStream in = zip.getInputStream(yml)) { this.description = new PluginDescriptionFile(in); }
            }
            this.dataFolder = new File(pluginsDir, description.getName());
            key = Long.toHexString(yml.getCrc()) + "-" + jar.length();
            // What the libraries it declares hold besides classes.
            try (InputStream in = PluginLoading.class.getResourceAsStream("/nativehost-files/" + key)) {
                if (in != null) {
                    java.nio.file.Path files = java.nio.file.Files.createDirectories(pluginsDir.toPath().resolve(".translated/files")).resolve(key + ".jar");
                    java.nio.file.Files.copy(in, files, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    super.addURL(files.toUri().toURL());
                }
            }
            try (InputStream in = PluginLoading.class.getResourceAsStream("/nativehost-properties/" + key)) {
                if (in != null) for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) System.setProperty(l.substring(0, l.indexOf('=')), l.substring(l.indexOf('=') + 1));
            }
            try (InputStream in = PluginLoading.class.getResourceAsStream("/nativehost-classes/" + key)) {
                if (in == null) throw new IOException(jar.getName() + " was not prepared for this program");
                for (String l : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                    if (l.isEmpty()) continue;
                    int i = l.indexOf(' ');
                    String from = i < 0 ? l : l.substring(0, i), to = i < 0 ? l : l.substring(i + 1);
                    names.put(from, to);
                    if (i >= 0) originals.put(to, from);
                    CLASS_OWNER.putIfAbsent(to, this);
                }
            }
        }

        @Override void keep() { super.keep(); inner.forEach(Loader::keep); }

        /** Loaders the plugin made for its own jars. */
        final List<Loader> inner = new java.util.concurrent.CopyOnWriteArrayList<>();
        final Map<Class<?>, Loader> loaders = new java.util.concurrent.ConcurrentHashMap<>();

        String image(String name) { return names.get(name); }
        String original(String name) { return originals.getOrDefault(name, name); }

        Class<?> compiled(String name) {
            String n = names.get(name);
            if (n == null) return null;
            try {
                return Class.forName(n, false, PluginLoading.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                return null;
            }
        }

        Object make(String type) throws Exception {
            Class<?> c = compiled(type);
            if (c == null) throw new ClassNotFoundException(type);
            var ctor = c.getDeclaredConstructor();
            ctor.setAccessible(true);
            try {
                return ctor.newInstance();
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof Error x) throw x;
                throw e.getCause() instanceof Exception x ? x : e;
            }
        }

        public JavaPlugin create() throws Exception {
            current = this;
            try {
                plugin = paper != null ? paper.create(this) : (JavaPlugin) make(description.getMain());
                return plugin;
            } finally {
                current = null;
            }
        }

        @Override
        public URL getResource(String name) {
            URL own = findResource(name);
            return own != null ? own : super.getResource(name);
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            try {
                ZipEntry e = zip.getEntry(name);
                if (e != null && !e.isDirectory()) return zip.getInputStream(e);
            } catch (IOException | IllegalStateException ignored) {
            }
            return super.getResourceAsStream(name);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            Class<?> c = compiled(name);
            if (c != null) return c;
            try {
                return present(super.loadClass(name, resolve));
            } catch (ClassNotFoundException e) {
                for (Unit u : UNITS) if (u != this && (c = u.compiled(name)) != null) return c;
                throw e;
            }
        }

        @Override
        public Class<?> loadClass(String name, boolean resolve, boolean global, boolean libraries) throws ClassNotFoundException {
            return loadClass(name, resolve);
        }

        @Override public PluginMeta getConfiguration() { return description; }
        @Override public void init(JavaPlugin p) { PluginLoading.init(p); }
        @Override public JavaPlugin getPlugin() { return plugin; }
        @Override public PluginClassLoaderGroup getGroup() { return null; }
        // Plugins sometimes close their loader while others still read from it.
        @Override public void close() {}
        @Override public String toString() { return "PluginClassLoader{plugin=" + (plugin == null ? null : plugin.getName()) + ", url=" + jar + "}"; }
    }

    static final List<Unit> UNITS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Classes compiled in this program for plugins that are not on the server any more: others must not find them. */
    private static final java.util.Set<String> ABSENT = new java.util.HashSet<>();

    /** Once every plugin of the server has its unit. */
    static void ready() throws IOException {
        java.util.Set<String> here = new java.util.HashSet<>();
        for (Unit u : UNITS) here.add(u.key);
        for (int i = 0;; i++) {
            String key = text("/nativehost-keys/" + i);
            if (key == null) return;
            if (here.contains(key)) continue;
            String classes = text("/nativehost-classes/" + key);
            if (classes != null) for (String l : classes.split("\n")) {
                String to = l.substring(l.indexOf(' ') + 1);
                if (!CLASS_OWNER.containsKey(to)) ABSENT.add(to);
            }
        }
    }
    private static String text(String name) throws IOException {
        try (InputStream in = PluginLoading.class.getResourceAsStream(name)) { return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8); }
    }
    static Class<?> present(Class<?> c) throws ClassNotFoundException {
        if (ABSENT.contains(c.getName())) throw new ClassNotFoundException(c.getName());
        return c;
    }

    static Unit owner(Class<?> c) {
        while (c.isArray()) c = c.getComponentType();
        return c.isPrimitive() ? null : CLASS_OWNER.get(c.getName());
    }

    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** The plugin whose code is running, from the innermost call. */
    static Unit caller() {
        Unit u = STACK.walk(s -> s.map(f -> CLASS_OWNER.get(f.getClassName())).filter(java.util.Objects::nonNull).findFirst().orElse(null));
        return u != null ? u : current;
    }

    /** Called by the JavaPlugin constructor. */
    public static void init(JavaPlugin plugin) {
        Unit u = current;
        if (u == null || CLASS_OWNER.get(plugin.getClass().getName()) != u) {
            throw new IllegalStateException("JavaPlugin requires to be created by a valid classloader.");
        }
        u.plugin = plugin;
        plugin.init(u.server, u.description, u.dataFolder, u.jar, u, u.description, PaperPluginLogger.getLogger(u.description));
    }

    public static JavaPlugin providing(Class<?> c) {
        Unit u = owner(c);
        if (u == null) throw new IllegalArgumentException(c + " is not provided by a plugin");
        if (u.plugin == null) throw new IllegalStateException("Cannot get plugin for " + c + " from a static initializer");
        return u.plugin;
    }

    public static EventExecutor executor(Method m, Class<? extends Event> type) {
        return (listener, event) -> {
            if (!type.isInstance(event)) return;
            try {
                m.invoke(listener, event);
            } catch (InvocationTargetException e) {
                throw new EventException(e.getCause());
            } catch (Throwable t) {
                throw new EventException(t);
            }
        };
    }

    /** Orders by depend/softdepend/loadbefore, original order otherwise. */
    public static List<Unit> order(List<Unit> in) {
        Map<String, Unit> byName = new HashMap<>();
        for (Unit u : in) {
            byName.put(u.description.getName(), u);
            for (String p : u.description.getProvides()) byName.putIfAbsent(p, u);
        }
        List<Unit> out = new ArrayList<>();
        java.util.Set<Unit> seen = new java.util.HashSet<>();
        for (Unit u : in) visit(u, in, byName, seen, out);
        return out;
    }

    private static void visit(Unit u, List<Unit> all, Map<String, Unit> byName, java.util.Set<Unit> seen, List<Unit> out) {
        if (!seen.add(u)) return;
        List<String> before = new ArrayList<>(u.description.getDepend());
        before.addAll(u.description.getSoftDepend());
        for (String d : before) if (byName.get(d) != null) visit(byName.get(d), all, byName, seen, out);
        for (Unit o : all) if (o.description.getLoadBefore().contains(u.description.getName())) visit(o, all, byName, seen, out);
        out.add(u);
    }
}
