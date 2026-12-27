package com.comphenix.protocol;

import com.comphenix.protocol.events.*;
import io.netty.buffer.*;
import java.util.Arrays;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;

public final class ListenerTest implements PacketListener {
    public Plugin getPlugin() { return null; }
    public ListeningWhitelist getSendingWhitelist() {
        return ListeningWhitelist.newBuilder().types(PacketType.Play.Server.SYSTEM_CHAT).build();
    }
    public ListeningWhitelist getReceivingWhitelist() {
        return ListeningWhitelist.newBuilder().types(PacketType.Play.Client.CHAT_COMMAND).build();
    }
    public void onPacketSending(PacketEvent e) { e.getPacket().getBooleans().write(0,true); }
    public void onPacketReceiving(PacketEvent e) { e.setCancelled(true); }
    public static void run() {
        NativeManager manager=new NativeManager();
        ListenerTest listener=new ListenerTest();
        manager.addPacketListener(listener);
        var hook=manager.new Hook(null);
        Component text=Component.text("hello");
        ByteBuf before=Unpooled.wrappedBuffer(Packets.chat(text,false));
        ByteBuf after=(ByteBuf)hook.process(before,true);
        if (before.refCnt()!=0 || !Arrays.equals(ByteBufUtil.getBytes(after),Packets.chat(text,true))) throw new AssertionError();
        after.release();
        ByteBuf command=Unpooled.wrappedBuffer(new byte[]{7,1,65});
        if (hook.process(command,false)!=null || command.refCnt()!=0) throw new AssertionError();
        manager.removePacketListener(listener);
        ByteBuf ignored=Unpooled.wrappedBuffer(new byte[]{7,1,65});
        if (hook.process(ignored,false)!=ignored) throw new AssertionError();
        ignored.release();
        manager.close();
    }
}
