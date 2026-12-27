package nativehost;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Accounts of the game, asked to its public service: names, identifiers and signed skins. Blocks the calling thread. */
public record Accounts(UUID id, String name, List<ProfileProperty> properties) {
    /** Without properties; null when nobody has this name. */
    public static Accounts named(String name) throws IOException {
        return name.matches("[A-Za-z0-9_]{1,16}") ? read("https://api.mojang.com/users/profiles/minecraft/" + name) : null;
    }
    /** With the signed skin; null for an unknown identifier. */
    public static Accounts of(UUID id) throws IOException {
        return id.version() != 4 ? null : read("https://sessionserver.mojang.com/session/minecraft/profile/" + id.toString().replace("-", "") + "?unsigned=false");
    }
    /** Both steps. */
    public static Accounts full(String name) throws IOException {
        Accounts a = named(name);
        return a == null ? null : of(a.id);
    }

    static void complete(org.mockbukkit.mockbukkit.profile.PlayerProfileMock p) {
        try {
            UUID id = p.getId();
            if (id == null) {
                Accounts a = p.getName() == null ? null : named(p.getName());
                if (a == null) return;
                p.setId(id = a.id);
                p.setName(a.name);
            }
            Accounts a = of(id);
            if (a == null) return;
            p.setName(a.name);
            p.setProperties(a.properties);
        } catch (IOException e) { Main.log.fine("No answer from the account service: " + e); }
    }

    private static Accounts read(String url) throws IOException {
        var c = (HttpURLConnection) URI.create(url).toURL().openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        try {
            if (c.getResponseCode() == 429 || c.getResponseCode() >= 500) throw new IOException("the account service answered " + c.getResponseCode());
            if (c.getResponseCode() != 200) return null;
            JsonObject o = JsonParser.parseReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8)).getAsJsonObject();
            var skins = new ArrayList<ProfileProperty>();
            if (o.has("properties")) for (var e : o.getAsJsonArray("properties")) {
                JsonObject p = e.getAsJsonObject();
                skins.add(new ProfileProperty(p.get("name").getAsString(), p.get("value").getAsString(), p.has("signature") ? p.get("signature").getAsString() : null));
            }
            return new Accounts(UUID.fromString(o.get("id").getAsString().replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5")), o.get("name").getAsString(), skins);
        } finally { c.disconnect(); }
    }
}
