package net.citizensnpcs.npc.skin.profile;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.io.IOException;
import java.util.function.Consumer;
import net.citizensnpcs.api.CitizensAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public final class ProfileFetcher {
    public static GameProfile profile(OfflinePlayer p) {
        var result = new GameProfile(p.getUniqueId(), p.getName());
        for (var prop : p.getPlayerProfile().getProperties())
            result.properties().put(prop.getName(), new Property(prop.getName(), prop.getValue(), prop.getSignature()));
        return result;
    }

    public static GameProfile local(String name) {
        OfflinePlayer player = Bukkit.getOfflinePlayerIfCached(name);
        if (player == null || player.getName() == null) return null;
        GameProfile result = profile(player);
        return result.properties().containsKey("textures") ? result : null;
    }

    public static void fetch(String name, Consumer<ProfileRequest> callback) {
        var request = new ProfileRequest(name, callback);
        GameProfile known = local(name);
        if (known != null) { request.setResult(known, ProfileFetchResult.SUCCESS); return; }
        Bukkit.getScheduler().runTaskAsynchronously(CitizensAPI.getPlugin(), () -> {
            GameProfile found = null;
            ProfileFetchResult state = ProfileFetchResult.FAILED;
            try {
                found = remote(name);
                state = found == null ? ProfileFetchResult.NOT_FOUND : ProfileFetchResult.SUCCESS;
            } catch (IOException | RuntimeException e) {
                Bukkit.getLogger().warning("Could not look up the profile of " + name + ": " + e);
            }
            request.setResult(found, state);
        });
    }

    private static GameProfile remote(String name) throws IOException {
        var account = nativehost.Accounts.full(name);
        if (account == null) return null;
        var result = new GameProfile(account.id(), account.name());
        for (var p : account.properties()) result.properties().put(p.getName(), new Property(p.getName(), p.getValue(), p.getSignature()));
        return result;
    }

    public static void fetchForced(String name, Consumer<ProfileRequest> callback) { fetch(name, callback); }
    public static void reset() {}
    public static void shutdown() {}
}
