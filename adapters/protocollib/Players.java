package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import java.util.*;

class ClientboundPlayerInfoRemovePacket implements Frame {
    public List<UUID> ids=new ArrayList<>();
    public void transfer(Wire w) {
        int n=w.count(ids.size());
        for (int i=0;i<n;i++) if (w.read) ids.add(w.uuid(null)); else w.uuid(ids.get(i));
    }
}
class ClientboundPlayerInfoUpdatePacket implements Frame {
    public Set<PlayerInfoAction> actions=EnumSet.noneOf(PlayerInfoAction.class);
    public List<PlayerInfoData> entries=new ArrayList<>();
    private static WrappedRemoteChatSessionData session(Wire w,WrappedRemoteChatSessionData remote) {
        if (!w.flag(remote!=null)) return null;
        if (!w.read) {
            var key=remote.getProfilePublicKey();
            w.uuid(remote.getSessionID()); w.l(key.getExpireTime().toEpochMilli());
            for (byte[] bytes:List.of(key.getKey().getEncoded(),key.getSignature())) { w.v(bytes.length); w.b.writeBytes(bytes); }
            return remote;
        }
        UUID id=w.uuid(null);
        var expires=java.time.Instant.ofEpochMilli(w.l(0));
        byte[] encoded=w.bytes(null,w.count(0)),signature=w.bytes(null,w.count(0));
        try {
            var key=java.security.KeyFactory.getInstance("RSA").generatePublic(new java.security.spec.X509EncodedKeySpec(encoded));
            return new WrappedRemoteChatSessionData(id,new WrappedProfilePublicKey.WrappedProfileKeyData(expires,key,signature));
        } catch (java.security.GeneralSecurityException ex) { throw new IllegalArgumentException("Invalid profile public key",ex); }
    }
    public void transfer(Wire w) {
        int bits=0;
        for (PlayerInfoAction a:actions) bits|=1<<a.ordinal();
        bits=w.u(bits);
        if (w.read) for (PlayerInfoAction a:PlayerInfoAction.values()) if ((bits & 1<<a.ordinal())!=0) actions.add(a);
        int n=w.count(entries.size());
        for (int i=0;i<n;i++) {
            PlayerInfoData e=w.read ? null : entries.get(i);
            UUID id=w.uuid(w.read ? null : e.getProfileId());
            WrappedGameProfile profile=w.read ? null : e.getProfile();
            if ((bits&1)!=0) {
                String name=w.str(w.read ? null : profile.getName());
                if (w.read) profile=new WrappedGameProfile(id,name);
                w.properties(profile);
            }
            var session=(bits&2)==0 ? null : session(w,w.read ? null : e.getRemoteChatSessionData());
            NativeGameMode mode=(bits&4)==0 ? null : NativeGameMode.values()[1+w.v(w.read ? 0 : e.getGameMode().ordinal()-1)];
            boolean listed=(bits&8)!=0 && w.flag(!w.read && e.isListed());
            int ping=(bits&16)==0 ? 0 : w.v(w.read ? 0 : e.getLatency());
            WrappedChatComponent display=(bits&32)==0 ? null : w.optional(w.read ? null : e.getDisplayName());
            int order=(bits&64)==0 ? 0 : w.v(w.read ? 0 : e.getListOrder());
            boolean hat=(bits&128)!=0 && w.flag(!w.read && e.isShowHat());
            if (w.read) entries.add(new PlayerInfoData(id,ping,listed,mode,profile,display,hat,order,session));
        }
    }
}
