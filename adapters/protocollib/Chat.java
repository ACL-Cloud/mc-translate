package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.WrappedChatComponent;
import java.util.*;
import com.comphenix.protocol.wrappers.WrappedMessageSignature;

class ClientboundSystemChatPacket implements Frame {
    public WrappedChatComponent content;
    public boolean overlay;
    public void transfer(Wire w) { content=w.text(content); overlay=w.flag(overlay); }
}
class ClientboundDisguisedChatPacket implements Frame {
    public WrappedChatComponent message;
    public int chatType;
    public WrappedChatComponent sender,target;
    public void transfer(Wire w) {
        message=w.text(message); chatType=w.v(chatType); sender=w.text(sender); target=w.optional(target);
    }
}
class ClientboundPlayerChatPacket implements Frame {
    public int globalIndex;
    public UUID sender=new UUID(0,0);
    public int index;
    public WrappedMessageSignature signature;
    public String message="";
    public java.time.Instant timestamp=java.time.Instant.EPOCH;
    public long salt;
    public List<Previous> previous=new ArrayList<>();
    public WrappedChatComponent unsignedContent;
    public int filter;
    public long[] mask=new long[0];
    public int chatType;
    public WrappedChatComponent name,target;
    record Previous(int id,byte[] signature) {}
    public void transfer(Wire w) {
        globalIndex=w.v(globalIndex); sender=w.uuid(sender); index=w.v(index);
        signature=w.signature(signature);
        message=w.str(message); timestamp=java.time.Instant.ofEpochMilli(w.l(timestamp.toEpochMilli())); salt=w.l(salt);
        int n=w.count(previous.size());
        for (int i=0;i<n;i++) {
            Previous p=w.read ? new Previous(0,null) : previous.get(i);
            int id=w.v(p.id);
            byte[] data=id==0 ? w.bytes(p.signature,256) : null;
            if (w.read) previous.add(new Previous(id,data));
        }
        unsignedContent=w.optional(unsignedContent); filter=w.v(filter);
        if (filter==2) {
            int length=w.count(mask.length);
            if (w.read) mask=new long[length];
            for (int i=0;i<length;i++) mask[i]=w.l(mask[i]);
        }
        chatType=w.v(chatType); name=w.text(name); target=w.optional(target);
    }
}
abstract class TextPacket implements Frame {
    public WrappedChatComponent text;
    public void transfer(Wire w) { text=w.text(text); }
}
class ClientboundSetTitleTextPacket extends TextPacket {}
class ClientboundSetSubtitleTextPacket extends TextPacket {}
class ClientboundSetActionBarTextPacket extends TextPacket {}
class ClientboundSetTitlesAnimationPacket implements Frame {
    public int fadeIn,stay,fadeOut;
    public void transfer(Wire w) { fadeIn=w.i(fadeIn); stay=w.i(stay); fadeOut=w.i(fadeOut); }
}
class ClientboundClearTitlesPacket implements Frame {
    public boolean reset;
    public void transfer(Wire w) { reset=w.flag(reset); }
}
class ClientboundTabListPacket implements Frame {
    public WrappedChatComponent header,footer;
    public void transfer(Wire w) { header=w.text(header); footer=w.text(footer); }
}
class ServerboundChatCommandPacket implements Frame {
    public String command="";
    public void transfer(Wire w) { command=w.str(command); }
}
class ServerboundChatPacket implements Frame {
    public String message="";
    public java.time.Instant timestamp=java.time.Instant.EPOCH;
    public long salt;
    public WrappedMessageSignature signature;
    public int offset;
    public byte[] acknowledged=new byte[3];
    public byte checksum;
    public void transfer(Wire w) {
        message=w.str(message); timestamp=java.time.Instant.ofEpochMilli(w.l(timestamp.toEpochMilli())); salt=w.l(salt);
        signature=w.signature(signature);
        offset=w.v(offset); acknowledged=w.bytes(acknowledged,3); checksum=w.octet(checksum);
    }
}
