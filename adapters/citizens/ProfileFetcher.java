package net.citizensnpcs.npc.skin.profile;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.function.Consumer;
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
        GameProfile result = local(name);
        request.setResult(result, result == null ? ProfileFetchResult.NOT_FOUND : ProfileFetchResult.SUCCESS);
    }

    public static void fetchForced(String name, Consumer<ProfileRequest> callback) { fetch(name, callback); }
    public static void reset() {}
    public static void shutdown() {}
}
