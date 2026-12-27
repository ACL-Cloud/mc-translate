package com.janboerman.invsee.spigot;

import com.janboerman.invsee.spigot.api.OfflinePlayerProvider;
import com.janboerman.invsee.spigot.api.Scheduler;
import com.janboerman.invsee.spigot.internal.*;
import com.janboerman.invsee.spigot.internal.proxy.Proxy;
import org.bukkit.plugin.Plugin;

public interface Setup {
    InvseePlatform platform();
    NamesAndUUIDs namesAndUUIDs();
    default OfflinePlayerProvider offlinePlayerProvider() { return null; }

    static Setup setup(Plugin plugin,Scheduler scheduler,OpenSpectatorsCache cache) {
        var server = plugin.getServer();
        var lookup = new NamesAndUUIDs(plugin,scheduler,new Proxy() {
            public boolean isEnabled() { return false; }
            public boolean isOnlineMode() { return server.getOnlineMode(); }
        });
        var platform = new Online(plugin);
        return new Setup() {
            public InvseePlatform platform() { return platform; }
            public NamesAndUUIDs namesAndUUIDs() { return lookup; }
            public OfflinePlayerProvider offlinePlayerProvider() {
                return new OfflinePlayerProvider() {
                    public void getAll(java.util.function.Consumer<String> out) { getWithPrefix("",out); }
                    public void getWithPrefix(String prefix,java.util.function.Consumer<String> out) {
                        for (var player : server.getOnlinePlayers()) if (player.getName().regionMatches(true,0,prefix,0,prefix.length()))
                            out.accept(player.getName());
                    }
                };
            }
        };
    }
}
