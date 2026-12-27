package com.comphenix.protocol.wrappers;

import com.google.common.collect.ImmutableList;
import com.google.gson.*;
import java.awt.image.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.bukkit.entity.Player;

public class WrappedServerPing implements ClonableWrapper {
    private final JsonObject data;
    private JsonObject hidden;
    private String original;
    private JsonObject snapshot;
    public WrappedServerPing() {
        this(new JsonObject());
        setVersionName("26.4.1"); setVersionProtocol(779); setMotD("");
        setPlayersMaximum(0); setPlayersOnline(0);
    }
    private WrappedServerPing(JsonObject data) { this.data=data; }
    public static WrappedServerPing fromHandle(Object o) { return new WrappedServerPing((JsonObject)o); }
    public static WrappedServerPing fromJson(String json) {
        WrappedServerPing ping=fromHandle(JsonParser.parseString(json).getAsJsonObject());
        ping.original=json; ping.snapshot=ping.data.deepCopy(); return ping;
    }
    public Object getHandle() { return data; }
    private JsonObject section(String name) {
        if (!data.has(name)) data.add(name,new JsonObject());
        return data.getAsJsonObject(name);
    }
    private int number(String name,String key) {
        if (!data.has(name) || !data.getAsJsonObject(name).has(key)) return 0;
        return data.getAsJsonObject(name).get(key).getAsInt();
    }
    public WrappedChatComponent getMotD() {
        return data.has("description") ? WrappedChatComponent.fromJson(data.get("description").toString()) : null;
    }
    public void setMotD(WrappedChatComponent c) { data.add("description",JsonParser.parseString(c.getJson())); }
    public void setMotD(String message) { setMotD(WrappedChatComponent.fromLegacyText(message)); }
    public CompressedImage getFavicon() {
        return data.has("favicon") ? CompressedImage.fromEncodedText(data.get("favicon").getAsString()) : null;
    }
    public void setFavicon(CompressedImage image) {
        if (image==null) data.remove("favicon"); else data.addProperty("favicon",image.toEncodedText());
    }
    public boolean isChatPreviewEnabled() { return data.has("previewsChat") && data.get("previewsChat").getAsBoolean(); }
    public void setChatPreviewEnabled(boolean b) { data.addProperty("previewsChat",b); }
    public boolean isEnforceSecureChat() { return data.has("enforcesSecureChat") && data.get("enforcesSecureChat").getAsBoolean(); }
    public void setEnforceSecureChat(boolean b) { data.addProperty("enforcesSecureChat",b); }
    public int getPlayersOnline() { return number("players","online"); }
    public void setPlayersOnline(int n) { section("players").addProperty("online",n); }
    public int getPlayersMaximum() { return number("players","max"); }
    public void setPlayersMaximum(int n) { section("players").addProperty("max",n); }
    public boolean isPlayersVisible() { return data.has("players"); }
    public void setPlayersVisible(boolean show) {
        if (show==isPlayersVisible()) return;
        if (show) data.add("players",hidden==null ? new JsonObject() : hidden);
        else hidden=data.remove("players").getAsJsonObject();
    }
    public ImmutableList<WrappedGameProfile> getPlayers() {
        var list=ImmutableList.<WrappedGameProfile>builder();
        if (isPlayersVisible() && section("players").has("sample")) for (var entry:section("players").getAsJsonArray("sample")) {
            JsonObject o=entry.getAsJsonObject();
            list.add(new WrappedGameProfile(o.get("id").getAsString(),o.get("name").getAsString()));
        }
        return list.build();
    }
    public void setPlayers(Iterable<? extends WrappedGameProfile> players) {
        JsonArray sample=new JsonArray();
        for (var p:players) {
            JsonObject o=new JsonObject(); o.addProperty("id",p.getId()); o.addProperty("name",p.getName()); sample.add(o);
        }
        section("players").add("sample",sample);
    }
    public void setBukkitPlayers(Iterable<? extends Player> players) {
        List<WrappedGameProfile> profiles=new ArrayList<>();
        players.forEach(p->profiles.add(WrappedGameProfile.fromPlayer(p))); setPlayers(profiles);
    }
    public String getVersionName() { return section("version").get("name").getAsString(); }
    public void setVersionName(String name) { section("version").addProperty("name",name); }
    public int getVersionProtocol() { return number("version","protocol"); }
    public void setVersionProtocol(int id) { section("version").addProperty("protocol",id); }
    public String toJson() { return data.equals(snapshot) ? original : data.toString(); }
    public WrappedServerPing deepClone() { return fromJson(toJson()); }
    public String toString() { return toJson(); }
    public int hashCode() { return data.hashCode(); }
    public boolean equals(Object o) { return o instanceof WrappedServerPing p && data.equals(p.data); }

    public static class CompressedImage {
        private final String mime;
        private final byte[] bytes;
        public CompressedImage(String mime,byte[] data) { this.mime=mime; bytes=data.clone(); }
        public static CompressedImage fromPng(InputStream stream) throws IOException { return fromPng(stream.readAllBytes()); }
        public static CompressedImage fromPng(byte[] bytes) { return new CompressedImage("image/png",bytes); }
        public static CompressedImage fromBase64Png(String s) { return fromPng(Base64.getDecoder().decode(s)); }
        public static CompressedImage fromPng(RenderedImage image) throws IOException {
            var out=new ByteArrayOutputStream(); ImageIO.write(image,"png",out); return fromPng(out.toByteArray());
        }
        public static CompressedImage fromEncodedText(String text) {
            int split=text.indexOf(";base64,");
            return new CompressedImage(text.substring(5,split),Base64.getDecoder().decode(text.substring(split+8)));
        }
        public String getMime() { return mime; }
        public byte[] getDataCopy() { return bytes.clone(); }
        public BufferedImage getImage() throws IOException { return ImageIO.read(new ByteArrayInputStream(bytes)); }
        public String toEncodedText() { return "data:"+mime+";base64,"+Base64.getEncoder().encodeToString(bytes); }
    }
}
