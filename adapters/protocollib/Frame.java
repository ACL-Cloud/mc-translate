package net.minecraft.network.protocol.game;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.PacketType.Play.*;
import io.netty.buffer.ByteBuf;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.protocol.Packet;

public interface Frame extends Packet<Object> {
    void transfer(Wire wire);

    record Format(int id, PacketType type, Supplier<Frame> factory) {
        public Class<?> handle() { return factory.get().getClass(); }
    }

    List<Format> FORMATS=List.of(
        new Format(125,Server.SYSTEM_CHAT,ClientboundSystemChatPacket::new),
        new Format(67,Server.CHAT,ClientboundPlayerChatPacket::new),
        new Format(34,Server.DISGUISED_CHAT,ClientboundDisguisedChatPacket::new),
        new Format(90,Server.SET_ACTION_BAR_TEXT,ClientboundSetActionBarTextPacket::new),
        new Format(115,Server.SET_SUBTITLE_TEXT,ClientboundSetSubtitleTextPacket::new),
        new Format(117,Server.SET_TITLE_TEXT,ClientboundSetTitleTextPacket::new),
        new Format(118,Server.SET_TITLES_ANIMATION,ClientboundSetTitlesAnimationPacket::new),
        new Format(15,Server.CLEAR_TITLES,ClientboundClearTitlesPacket::new),
        new Format(126,Server.PLAYER_LIST_HEADER_FOOTER,ClientboundTabListPacket::new),
        new Format(33,Server.KICK_DISCONNECT,net.minecraft.network.protocol.common.ClientboundDisconnectPacket::new),
        new Format(9,Client.CHAT,ServerboundChatPacket::new),
        new Format(7,Client.CHAT_COMMAND,ServerboundChatCommandPacket::new)
    );
    static Format format(PacketType type) {
        return FORMATS.stream().filter(f->f.type.equals(type)).findFirst().orElseThrow(()->new IllegalArgumentException(type.name()));
    }
    static Frame decode(PacketType type,ByteBuf b) {
        Frame frame=format(type).factory.get();
        frame.transfer(new Wire(b,true));
        if (b.isReadable()) throw new IllegalArgumentException("Unexpected trailing bytes");
        return frame;
    }
    static void encode(Object frame,ByteBuf b) { ((Frame)frame).transfer(new Wire(b,false)); }
    static int id(ByteBuf b,int value,boolean read) { return new Wire(b,read).v(value); }
}
