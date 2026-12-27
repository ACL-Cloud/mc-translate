package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import java.util.*;

public class ClientboundPlayerInfoUpdatePacket implements Frame {
    public record Entry(UUID id,WrappedGameProfile profile,boolean listed,int latency,NativeGameMode mode,
                        WrappedChatComponent display,boolean hat,int order,WrappedRemoteChatSessionData session) {}
    public Set<PlayerInfoAction> actions=EnumSet.noneOf(PlayerInfoAction.class);
    public List<Entry> entries=new ArrayList<>();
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
            Entry e=w.read ? null : entries.get(i);
            UUID id=w.uuid(w.read ? null : e.id);
            WrappedGameProfile profile=w.read ? null : e.profile;
            if ((bits&1)!=0) {
                String name=w.str(w.read ? null : profile.getName());
                if (w.read) profile=new WrappedGameProfile(id,name);
                w.properties(profile);
            }
            var session=(bits&2)==0 ? null : session(w,w.read ? null : e.session);
            NativeGameMode mode=(bits&4)==0 ? null : NativeGameMode.values()[1+w.v(w.read ? 0 : e.mode.ordinal()-1)];
            boolean listed=(bits&8)!=0 && w.flag(!w.read && e.listed);
            int ping=(bits&16)==0 ? 0 : w.v(w.read ? 0 : e.latency);
            WrappedChatComponent display=(bits&32)==0 ? null : w.optional(w.read ? null : e.display);
            int order=(bits&64)==0 ? 0 : w.v(w.read ? 0 : e.order);
            boolean hat=(bits&128)!=0 && w.flag(!w.read && e.hat);
            if (w.read) entries.add(new Entry(id,profile,listed,ping,mode,display,hat,order,session));
        }
    }
}
