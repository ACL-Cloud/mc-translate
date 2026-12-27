package com.comphenix.protocol.wrappers;

import java.security.PublicKey;
import java.time.Instant;
import java.util.Base64;
import org.bukkit.entity.Player;

public class WrappedProfilePublicKey extends AbstractWrapper {
    public WrappedProfilePublicKey(Object o) { super(WrappedProfileKeyData.class); setHandle(o); }
    public WrappedProfilePublicKey(WrappedProfileKeyData data) { this((Object)data); }
    public static WrappedProfilePublicKey ofPlayer(Player player) {
        var session=WrappedRemoteChatSessionData.fromPlayer(player);
        return session==null ? null : new WrappedProfilePublicKey(session.getProfilePublicKey());
    }
    public WrappedProfileKeyData getKeyData() { return (WrappedProfileKeyData)handle; }
    public void setKeyData(WrappedProfileKeyData key) { setHandle(key); }

    public static class WrappedProfileKeyData extends AbstractWrapper {
        private record Info(Instant expires,PublicKey key,byte[] signature) {}
        public WrappedProfileKeyData(Object o) { super(Info.class); setHandle(o); }
        public WrappedProfileKeyData(Instant expires,PublicKey key,byte[] signature) { this(new Info(expires,key,signature)); }
        public Instant getExpireTime() { return ((Info)handle).expires; }
        public void setExpireTime(Instant expires) { setHandle(new Info(expires,getKey(),getSignature())); }
        public boolean isExpired() { return !Instant.now().isBefore(getExpireTime()); }
        public String getSignedPayload() {
            String encoded=Base64.getMimeEncoder(76,new byte[]{10}).encodeToString(getKey().getEncoded());
            return getExpireTime().toEpochMilli()+"-----BEGIN RSA PUBLIC KEY-----\n"+encoded+"\n-----END RSA PUBLIC KEY-----\n";
        }
        public PublicKey getKey() { return ((Info)handle).key; }
        public void setKey(PublicKey key) { setHandle(new Info(getExpireTime(),key,getSignature())); }
        public byte[] getSignature() { return ((Info)handle).signature; }
        public void setSignature(byte[] signature) { setHandle(new Info(getExpireTime(),getKey(),signature)); }
    }
}
