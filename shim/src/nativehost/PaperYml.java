package nativehost;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.yaml.snakeyaml.Yaml;

/** paper-plugin.yml: same content as plugin.yml, with dependencies written another way and an optional first step. */
final class PaperYml {
    final PluginDescriptionFile description;
    final String bootstrapper;
    PluginBootstrap bootstrap;

    @SuppressWarnings("unchecked")
    PaperYml(InputStream in) throws Exception {
        Map<String, Object> y = new Yaml().load(new InputStreamReader(in, StandardCharsets.UTF_8));
        Map<String, Object> out = new LinkedHashMap<>();
        for (String k : List.of("name", "version", "main", "description", "author", "authors", "contributors", "website", "prefix", "load", "permissions", "provides", "folia-supported")) if (y.get(k) != null) out.put(k, y.get(k));
        if (y.get("api-version") != null) out.put("api-version", y.get("api-version").toString());
        if (y.get("defaultPerm") != null) out.put("default-permission", y.get("defaultPerm"));
        if (y.get("version") != null) out.put("version", y.get("version").toString());
        bootstrapper = (String) y.get("bootstrapper");
        List<String> depend = new ArrayList<>(), soft = new ArrayList<>(), before = new ArrayList<>();
        if (y.get("dependencies") instanceof Map<?, ?> d) {
            // Both the current form (bootstrap, server) and the first one (a list).
            for (Object part : d.values()) if (part instanceof Map<?, ?> m) for (var e : m.entrySet()) {
                Map<String, Object> o = e.getValue() instanceof Map<?, ?> x ? (Map<String, Object>) x : Map.of();
                String name = e.getKey().toString(), load = String.valueOf(o.getOrDefault("load", "OMIT"));
                if (load.equals("AFTER")) before.add(name);
                else if (Boolean.FALSE.equals(o.get("required"))) soft.add(name);
                else depend.add(name);
            }
        }
        out.put("depend", depend);
        out.put("softdepend", soft);
        out.put("loadbefore", before);
        description = new PluginDescriptionFile(new StringReader(new Yaml().dump(out)));
    }

    JavaPlugin create(PluginLoading.Unit u) throws Exception {
        if (bootstrap != null) return bootstrap.createPlugin(new Context(u));
        return (JavaPlugin) u.make(description.getMain());
    }

    /** Runs before any plugin is created. */
    void start(PluginLoading.Unit u) throws Exception {
        if (bootstrapper == null) return;
        PluginBootstrap b = (PluginBootstrap) u.make(bootstrapper);
        b.bootstrap(new Context(u));
        bootstrap = b;
    }

    private record Context(PluginLoading.Unit u) implements BootstrapContext {
        @Override public PluginMeta getConfiguration() { return u.description; }
        @Override public Path getDataDirectory() { return u.dataFolder.toPath(); }
        @Override public ComponentLogger getLogger() { return ComponentLogger.logger(u.description.getName()); }
        @Override public Path getPluginSource() { return u.jar.toPath(); }
        @Override public PluginMeta getPluginMeta() { return u.description; }
        @Override public LifecycleEventManager<BootstrapContext> getLifecycleManager() { return new org.mockbukkit.mockbukkit.plugin.lifecycle.event.LifecycleEventManagerMock<>(this, () -> true); }
    }
}
