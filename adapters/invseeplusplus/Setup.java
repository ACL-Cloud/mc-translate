package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.OfflinePlayerProvider;
import com.janboerman.invsee.spigot.api.Scheduler;
import com.janboerman.invsee.spigot.internal.*;
import com.janboerman.invsee.spigot.internal.proxy.Proxy;
import org.bukkit.plugin.Plugin;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface Setup {
    InvseePlatform platform();
    NamesAndUUIDs namesAndUUIDs();
    default OfflinePlayerProvider offlinePlayerProvider() { return null; }

    static Setup setup(Plugin plugin,Scheduler scheduler,OpenSpectatorsCache cache) {
        var server = plugin.getServer();
        var lookup = new NamesAndUUIDs(plugin,scheduler,new Proxy() {
            public boolean isEnabled() { return false; }
            public boolean isOnlineMode() { return server.getOnlineMode(); }
        }) {
            @Override public CompletableFuture<Optional<UUID>> resolveUUID(String name) {
                var known = server.getOfflinePlayerIfCached(name);
                if (known!=null) return CompletableFuture.completedFuture(Optional.of(known.getUniqueId()));
                if (!server.getOnlineMode()) return CompletableFuture.completedFuture(Optional.of(server.getPlayerUniqueId(name)));
                return super.resolveUUID(name).thenApply(found -> found.or(() ->
                        Optional.of(UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8)))));
            }
        };
        var platform = new Online(plugin,cache);
        return new Setup() {
            public InvseePlatform platform() { return platform; }
            public NamesAndUUIDs namesAndUUIDs() { return lookup; }
            public OfflinePlayerProvider offlinePlayerProvider() {
                return new OfflinePlayerProvider() {
                    public void getAll(java.util.function.Consumer<String> out) { getWithPrefix("",out); }
                    public void getWithPrefix(String prefix,java.util.function.Consumer<String> out) {
                        var names = new java.util.LinkedHashSet<String>();
                        for (var player : server.getOnlinePlayers()) names.add(player.getName());
                        for (var player : server.getOfflinePlayers()) names.add(player.getName());
                        for (var name : names) if (name!=null && name.regionMatches(true,0,prefix,0,prefix.length())) out.accept(name);
                    }
                };
            }
        };
    }
}
