package net.minecraft.network.protocol.game;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.utility.*;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import io.netty.buffer.*;
import java.util.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;

public final class RoundTrip {
    static byte[] encode(PacketContainer p) {
        ByteBuf b=Unpooled.buffer();
        try { Frame.id(b,p.getId(),false); Frame.encode(p.getHandle(),b); return ByteBufUtil.getBytes(b); }
        finally { b.release(); }
    }
    static PacketContainer check(PacketType type,byte[] data) {
        ByteBuf b=Unpooled.wrappedBuffer(data);
        try {
            if (Frame.id(b,0,true)!=Frame.format(type).id()) throw new AssertionError(type.name());
            PacketContainer p=PacketContainer.fromPacket(PacketContainer.deserializeFromBuffer(type,b));
            if (!type.equals(p.getType()) || !Arrays.equals(data,encode(p))) throw new AssertionError(type.name());
            return p;
        } finally { b.release(); }
    }
    public static void main(String[] args) throws Exception {
        MinecraftVersion.setCurrentVersion(new MinecraftVersion(26,4,1));
        // No CraftServer exists in the standalone test.
        var root=MinecraftReflection.class.getDeclaredField("MINECRAFT_FULL_PACKAGE");
        root.setAccessible(true); root.set(null,"net.minecraft");
        for (var f:Frame.FORMATS) check(f.type(),encode(new PacketContainer(f.type())));
        var chat=check(PacketType.Play.Server.SYSTEM_CHAT,Packets.chat(Component.text("été"),false));
        chat.getChatComponents().write(0,WrappedChatComponent.fromText("ok"));
        chat.getBooleans().write(0,true);
        if (!Arrays.equals(encode(chat),Packets.chat(Component.text("ok"),true))) throw new AssertionError();
        com.comphenix.protocol.ListenerTest.run();
        System.out.println(Frame.FORMATS.size()+" round trips OK");
    }
}
