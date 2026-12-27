package nativehost;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Names of constants in older API versions, for plugins that look them up by name. */
public final class Legacy {
    private static final Map<String, Map<String, String>> NAMES = new HashMap<>();
    static {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(Legacy.class.getResourceAsStream("/nativehost-renames.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null;) {
                if (l.isBlank() || l.startsWith("#")) continue;
                String[] w = l.trim().split("\\s+");
                Map<String, String> m = NAMES.computeIfAbsent(w[0], k -> new HashMap<>());
                for (int i = 1; i < w.length; i++) m.put(w[i].substring(0, w[i].indexOf('=')), w[i].substring(w[i].indexOf('=') + 1));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
    private Legacy() {}

    /** The version announced to a plugin that refuses this one. */
    public static io.papermc.paper.ServerBuildInfo build(String version) { return new org.mockbukkit.mockbukkit.services.ServerBuildInfoMock(version); }

    public static String constant(String name, String owner) { return name == null ? null : NAMES.getOrDefault(owner, Map.of()).getOrDefault(name, name); }
}
