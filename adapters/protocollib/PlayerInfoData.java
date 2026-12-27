package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.reflect.EquivalentConverter;
import com.comphenix.protocol.wrappers.EnumWrappers.NativeGameMode;
import com.comphenix.protocol.wrappers.WrappedProfilePublicKey.WrappedProfileKeyData;
import java.util.UUID;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry;

public class PlayerInfoData {
    private final Entry data;
    private final WrappedProfileKeyData legacy;
    private PlayerInfoData(Entry data,WrappedProfileKeyData legacy) { this.data=data; this.legacy=legacy; }
    public PlayerInfoData(WrappedGameProfile profile,int ping,NativeGameMode mode,WrappedChatComponent display) {
        this(profile.getUUID(),ping,true,mode,profile,display);
    }
    public PlayerInfoData(WrappedGameProfile profile,int ping,NativeGameMode mode,WrappedChatComponent display,WrappedProfileKeyData key) {
        this(profile.getUUID(),ping,true,mode,profile,display,key);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,WrappedChatComponent display) {
        this(id,ping,listed,mode,profile,display,false,0,null);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,
                          WrappedChatComponent display,WrappedProfileKeyData key) {
        this(new Entry(id,profile,listed,ping,mode,display,false,0,null),key);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,
                          WrappedChatComponent display,WrappedRemoteChatSessionData session) {
        this(id,ping,listed,mode,profile,display,false,0,session);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,
                          WrappedChatComponent display,int order,WrappedRemoteChatSessionData session) {
        this(id,ping,listed,mode,profile,display,false,order,session);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,
                          WrappedChatComponent display,boolean hat,WrappedRemoteChatSessionData session) {
        this(id,ping,listed,mode,profile,display,hat,0,session);
    }
    public PlayerInfoData(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,
                          WrappedChatComponent display,boolean hat,int order,WrappedRemoteChatSessionData session) {
        this(new Entry(id==null && profile!=null ? profile.getUUID() : id,profile,listed,ping,mode,display,hat,order,session),null);
    }
    public UUID getProfileId() { return data.id(); }
    public WrappedGameProfile getProfile() { return data.profile(); }
    public int getPing() { return getLatency(); }
    public int getLatency() { return data.latency(); }
    public boolean isListed() { return data.listed(); }
    public NativeGameMode getGameMode() { return data.mode(); }
    public WrappedChatComponent getDisplayName() { return data.display(); }
    public boolean isShowHat() { return data.hat(); }
    public int getListOrder() { return data.order(); }
    public WrappedRemoteChatSessionData getRemoteChatSessionData() { return data.session(); }
    public WrappedProfileKeyData getProfileKeyData() { return data.session()==null ? legacy : data.session().getProfilePublicKey(); }
    public static EquivalentConverter<PlayerInfoData> getConverter() {
        return Converters.handle(v->v.data,x->new PlayerInfoData((Entry)x,null),PlayerInfoData.class);
    }
    public int hashCode() { return data.hashCode(); }
    public boolean equals(Object other) { return other instanceof PlayerInfoData p && data.equals(p.data); }
    public String toString() { return data.toString(); }
}
