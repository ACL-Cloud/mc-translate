package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.wrappers.WrappedProfilePublicKey.WrappedProfileKeyData;
import java.util.UUID;
import org.bukkit.entity.Player;

public class WrappedRemoteChatSessionData extends AbstractWrapper {
    private record Session(UUID id,WrappedProfileKeyData key) {}
    public WrappedRemoteChatSessionData(Object handle) { super(Session.class); setHandle(handle); }
    public WrappedRemoteChatSessionData(UUID id,WrappedProfileKeyData key) { this(new Session(id,key)); }
    public UUID getSessionID() { return ((Session)handle).id; }
    public void setSessionID(UUID id) { setHandle(new Session(id,getProfilePublicKey())); }
    public WrappedProfileKeyData getProfilePublicKey() { return ((Session)handle).key; }
    public void setProfilePublicKey(WrappedProfileKeyData key) { setHandle(new Session(getSessionID(),key)); }
    public static WrappedRemoteChatSessionData fromPlayer(Player player) { return null; }
    public int hashCode() { return handle.hashCode(); }
    public boolean equals(Object other) { return super.equals(other); }
    public String toString() { return "Chat session "+getSessionID(); }
}
