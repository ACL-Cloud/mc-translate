package net.citizensnpcs.npc.skin.profile;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Consumer;
import net.citizensnpcs.api.CitizensAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.json.simple.*;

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

    private static JSONObject read(String url) throws IOException {
        var c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        if (c.getResponseCode() != 200) return null;
        try (var in = new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)) {
            return (JSONObject) JSONValue.parse(in);
        } finally { c.disconnect(); }
    }

    private static GameProfile remote(String name) throws IOException {
        var player = read("https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(name, StandardCharsets.UTF_8));
        if (player == null) return null;
        var id = (String) player.get("id");
        var full = read("https://sessionserver.mojang.com/session/minecraft/profile/" + id + "?unsigned=false");
        if (full == null) return null;
        var result = new GameProfile(new UUID(Long.parseUnsignedLong(id.substring(0, 16), 16), Long.parseUnsignedLong(id.substring(16), 16)), (String) full.get("name"));
        for (Object o : (JSONArray) full.get("properties")) {
            var p = (JSONObject) o;
            result.properties().put((String) p.get("name"), new Property((String) p.get("name"), (String) p.get("value"), (String) p.get("signature")));
        }
        return result;
    }

    public static void fetchForced(String name, Consumer<ProfileRequest> callback) { fetch(name, callback); }
    public static void reset() {}
    public static void shutdown() {}
}
