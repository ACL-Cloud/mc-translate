package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.error.ReportType;
import com.google.common.collect.*;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.*;
import java.util.*;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class WrappedGameProfile extends AbstractWrapper {
    public static final ReportType REPORT_INVALID_UUID=new ReportType("Invalid profile UUID");
    private static final UUID EMPTY=new UUID(0,0);
    private final Multimap<String,WrappedSignedProperty> properties=ArrayListMultimap.create();
    public WrappedGameProfile(UUID id,String name) {
        super(GameProfile.class);
        setHandle(new GameProfile(Objects.requireNonNullElse(id,EMPTY),Objects.toString(name,""),new PropertyMap(Multimaps.transformValues(properties,p->(Property)p.getHandle()))));
    }
    public WrappedGameProfile(String id,String name) { this(parse(id),name); }
    private static UUID parse(String id) { return id==null || id.isBlank() ? EMPTY : UUID.fromString(id); }
    public static WrappedGameProfile fromHandle(Object handle) {
        if (handle==null) return null;
        GameProfile profile=(GameProfile)handle;
        WrappedGameProfile result=new WrappedGameProfile(profile.id(),profile.name());
        profile.properties().forEach((k,v)->result.properties.put(k,WrappedSignedProperty.fromHandle(v)));
        return result;
    }
    public static WrappedGameProfile fromOfflinePlayer(OfflinePlayer p) {
        if (p instanceof Player player) return fromPlayer(player);
        return new WrappedGameProfile(p.getUniqueId(),Objects.toString(p.getName(),""));
    }
    public static WrappedGameProfile fromPlayer(Player p) {
        WrappedGameProfile profile=new WrappedGameProfile(p.getUniqueId(),p.getName());
        for (var prop:p.getPlayerProfile().getProperties())
            profile.properties.put(prop.getName(),new WrappedSignedProperty(prop.getName(),prop.getValue(),prop.getSignature()));
        return profile;
    }
    public UUID getUUID() { return ((GameProfile)handle).id(); }
    public String getId() { return getUUID().toString(); }
    public String getName() { return ((GameProfile)handle).name(); }
    public Multimap<String,WrappedSignedProperty> getProperties() { return properties; }
    public WrappedGameProfile withName(String name) { return copy(getUUID(),name); }
    public WrappedGameProfile withId(String id) { return copy(parse(id),getName()); }
    private WrappedGameProfile copy(UUID id,String name) {
        WrappedGameProfile result=new WrappedGameProfile(id,name); result.properties.putAll(properties); return result;
    }
    public boolean isComplete() { return !getUUID().equals(EMPTY) && !getName().isBlank(); }
    public boolean equals(Object o) { return o instanceof WrappedGameProfile p && getUUID().equals(p.getUUID()) && getName().equals(p.getName()); }
    public int hashCode() { return Objects.hash(getUUID(),getName()); }
    public String toString() { return getName()+" ("+getId()+")"; }
}
