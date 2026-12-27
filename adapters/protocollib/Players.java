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
    private static final class Entry extends PlayerInfoData {
        final byte[] session;
        Entry(UUID id,int ping,boolean listed,NativeGameMode mode,WrappedGameProfile profile,WrappedChatComponent display,
              boolean hat,int order,byte[] session) {
            super(id,ping,listed,mode,profile,display,hat,order,null);
            this.session=session;
        }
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
                var props=profile.getProperties();
                int count=w.count(props.size());
                if (w.read) for (int j=0;j<count;j++) {
                    String key=w.str(null),value=w.str(null);
                    props.put(key,new WrappedSignedProperty(key,value,w.flag(false)?w.str(null):null));
                } else for (var p:props.values()) {
                    w.str(p.getName()); w.str(p.getValue()); if (w.flag(p.hasSignature())) w.str(p.getSignature());
                }
            }
            byte[] session=null;
            if ((bits&2)!=0) {
                if (w.read) {
                    int start=w.b.readerIndex();
                    if (w.flag(false)) { w.b.skipBytes(24); for (int k=0;k<2;k++) w.b.skipBytes(w.count(0)); }
                    session=io.netty.buffer.ByteBufUtil.getBytes(w.b,start,w.b.readerIndex()-start);
                } else if (e instanceof Entry entry && entry.session!=null) w.b.writeBytes(entry.session);
                else if (w.flag(e.getRemoteChatSessionData()!=null)) {
                    var remote=e.getRemoteChatSessionData(); var key=remote.getProfilePublicKey();
                    w.uuid(remote.getSessionID()); w.l(key.getExpireTime().toEpochMilli());
                    for (byte[] bytes:List.of(key.getKey().getEncoded(),key.getSignature())) { w.v(bytes.length); w.b.writeBytes(bytes); }
                }
            }
            NativeGameMode mode=(bits&4)==0 ? null : NativeGameMode.values()[1+w.v(w.read ? 0 : e.getGameMode().ordinal()-1)];
            boolean listed=(bits&8)!=0 && w.flag(!w.read && e.isListed());
            int ping=(bits&16)==0 ? 0 : w.v(w.read ? 0 : e.getLatency());
            WrappedChatComponent display=(bits&32)==0 ? null : w.optional(w.read ? null : e.getDisplayName());
            int order=(bits&64)==0 ? 0 : w.v(w.read ? 0 : e.getListOrder());
            boolean hat=(bits&128)!=0 && w.flag(!w.read && e.isShowHat());
            if (w.read) entries.add(new Entry(id,ping,listed,mode,profile,display,hat,order,session));
        }
    }
}
