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
import java.util.Collections;
import java.util.Enumeration;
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
    public static final class Unit extends ClassLoader implements ConfiguredPluginClassLoader {
        final File jar;
        final File dataFolder;
        final Server server;
        final ZipFile zip;
        public final PluginDescriptionFile description;
        JavaPlugin plugin;

        public Unit(Server server, File jar, File pluginsDir) throws Exception {
            super(PluginLoading.class.getClassLoader());
            this.server = server;
            this.jar = jar;
            this.zip = new ZipFile(jar);
            ZipEntry yml = zip.getEntry("plugin.yml");
            if (yml == null) yml = zip.getEntry("paper-plugin.yml");
            if (yml == null) throw new IOException("plugin.yml not found in " + jar.getName());
            try (InputStream in = zip.getInputStream(yml)) {
                this.description = new PluginDescriptionFile(in);
            }
            this.dataFolder = new File(pluginsDir, description.getName());
            for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements();) {
                String n = e.nextElement().getName();
                if (n.endsWith(".class")) CLASS_OWNER.putIfAbsent(n.substring(0, n.length() - 6).replace('/', '.'), this);
            }
        }

        public JavaPlugin create() throws Exception {
            current = this;
            try {
                Class<?> main = Class.forName(description.getMain());
                var ctor = main.getDeclaredConstructor();
                ctor.setAccessible(true);
                plugin = (JavaPlugin) ctor.newInstance();
                return plugin;
            } catch (InvocationTargetException e) {
                throw e.getCause() instanceof Exception x ? x : e;
            } finally {
                current = null;
            }
        }

        @Override
        protected URL findResource(String name) {
            ZipEntry e = zip.getEntry(name);
            if (e == null) return null;
            try {
                return new URL("jar:" + jar.toURI() + "!/" + name);
            } catch (IOException ex) {
                return null;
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
                if (e != null) return zip.getInputStream(e);
            } catch (IOException ignored) {
            }
            return super.getResourceAsStream(name);
        }

        @Override
        protected Enumeration<URL> findResources(String name) {
            URL u = findResource(name);
            return u == null ? Collections.emptyEnumeration() : Collections.enumeration(List.of(u));
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            return Class.forName(name);
        }

        @Override
        public Class<?> loadClass(String name, boolean resolve, boolean global, boolean libraries) throws ClassNotFoundException {
            return Class.forName(name);
        }

        @Override public PluginMeta getConfiguration() { return description; }
        @Override public void init(JavaPlugin p) { PluginLoading.init(p); }
        @Override public JavaPlugin getPlugin() { return plugin; }
        @Override public PluginClassLoaderGroup getGroup() { return null; }
        @Override public void close() throws IOException { zip.close(); }
    }

    /** Called by the JavaPlugin constructor. */
    public static void init(JavaPlugin plugin) {
        Unit u = current;
        if (u == null || !u.description.getMain().equals(plugin.getClass().getName())) {
            throw new IllegalStateException("JavaPlugin requires to be created by a valid classloader.");
        }
        u.plugin = plugin;
        plugin.init(u.server, u.description, u.dataFolder, u.jar, u, u.description, PaperPluginLogger.getLogger(u.description));
    }

    public static JavaPlugin providing(Class<?> c) {
        Unit u = CLASS_OWNER.get(c.getName());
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
