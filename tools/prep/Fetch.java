import io.papermc.paper.plugin.bootstrap.PluginProviderContext;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.ClassPathLibrary;
import java.io.*;
import java.lang.reflect.Proxy;
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.LibraryLoader;
import org.yaml.snakeyaml.Yaml;

/** Libraries a plugin declares ("libraries:" or a paper-plugin.yml loader), put in CAPTURED/key/ : Fetch CAPTURED JAR... */
public final class Fetch {
    public static void main(String[] a) throws Exception {
        for (int i = 1; i < a.length; i++) {
            File jar = new File(a[i]);
            List<Path> found = new ArrayList<>();
            Path to;
            try (ZipFile z = new ZipFile(jar)) {
                to = Path.of(a[0], Prep.key(z, jar));
                if (Files.exists(to.resolve("fetched"))) continue;
                ZipEntry paper = z.getEntry("paper-plugin.yml"), yml = z.getEntry("plugin.yml");
                if (paper != null) {
                    Map<String, Object> y = new Yaml().load(z.getInputStream(paper));
                    if (y.get("loader") instanceof String l) try (URLClassLoader cl = new URLClassLoader(new URL[]{jar.toURI().toURL()}, Fetch.class.getClassLoader())) {
                        PluginLoader p = (PluginLoader) cl.loadClass(l).getDeclaredConstructor().newInstance();
                        p.classloader(new Builder(jar, y, found));
                    }
                } else if (yml != null) {
                    PluginDescriptionFile d = new PluginDescriptionFile(z.getInputStream(yml));
                    if (!d.getLibraries().isEmpty()) {
                        LibraryLoader.LIBRARY_LOADER_FACTORY = (urls, parent) -> {
                            for (URL u : urls) try { found.add(Path.of(u.toURI())); } catch (URISyntaxException e) { throw new IllegalStateException(e); }
                            return new URLClassLoader(urls, parent);
                        };
                        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.WARNING);
                        new LibraryLoader(java.util.logging.Logger.getLogger("Fetch")).createLoader(d);
                    }
                }
            }
            Files.createDirectories(to);
            for (Path p : found) Files.copy(p, to.resolve("lib-" + p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(to.resolve("fetched"), "");
        }
    }

    record Builder(File jar, Map<String, Object> y, List<Path> found) implements PluginClasspathBuilder {
        @Override public PluginClasspathBuilder addLibrary(ClassPathLibrary l) {
            try { l.register(found::add); } catch (Exception e) { throw new IllegalStateException(e); }
            return this;
        }
        @Override public PluginClasspathBuilder addToPluginClasspath(Path p) { found.add(p); return this; }
        @Override public PluginProviderContext getContext() {
            PluginMeta m = (PluginMeta) Proxy.newProxyInstance(Fetch.class.getClassLoader(), new Class<?>[]{PluginMeta.class}, (p, me, args) -> switch (me.getName()) {
                case "getName" -> y.get("name"); case "getVersion" -> String.valueOf(y.get("version")); case "getMainClass" -> y.get("main"); case "getAPIVersion" -> String.valueOf(y.get("api-version"));
                default -> me.getReturnType() == List.class ? List.of() : null;
            });
            return new PluginProviderContext() {
                @Override public PluginMeta getConfiguration() { return m; }
                @Override public Path getDataDirectory() { return Path.of("plugins", (String) y.get("name")); }
                @Override public ComponentLogger getLogger() { return ComponentLogger.logger("Fetch"); }
                @Override public Path getPluginSource() { return jar.toPath(); }
            };
        }
    }
}
