package com.comphenix.protocol;

import com.comphenix.protocol.events.*;
import io.netty.buffer.*;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import java.util.Arrays;
import java.util.concurrent.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;

public class ListenerTest implements PacketListener {
    private final ListenerPriority priority;
    private Thread thread;
    private boolean observed;
    private ListenerTest(ListenerPriority priority) { this.priority=priority; }
    public Plugin getPlugin() { return null; }
    public ListeningWhitelist getSendingWhitelist() {
        return ListeningWhitelist.newBuilder().types(PacketType.Play.Server.SYSTEM_CHAT,PacketType.Status.Server.SERVER_INFO)
            .priority(priority).options(java.util.Set.of(ListenerOptions.ASYNC)).build();
    }
    public ListeningWhitelist getReceivingWhitelist() {
        return ListeningWhitelist.newBuilder().types(PacketType.Play.Client.CHAT_COMMAND).priority(priority).build();
    }
    public void onPacketSending(PacketEvent e) {
        thread=Thread.currentThread();
        if (e.getPacketType()==PacketType.Status.Server.SERVER_INFO) {
            if (!e.isReadOnly()) e.getPacket().getServerPings().read(0).setPlayersOnline(42);
        } else if (e.isReadOnly()) observed=e.getPacket().getBooleans().read(0);
        else e.getPacket().getBooleans().write(0,true);
    }
    public void onPacketReceiving(PacketEvent e) {
        if (!e.isReadOnly()) e.setCancelled(true); else if (!e.isCancelled()) throw new AssertionError();
    }
    private static void testInjection() {
        EmbeddedChannel channel=new EmbeddedChannel();
        channel.pipeline().addLast("decoder",new ChannelInboundHandlerAdapter());
        NativeManager manager=new NativeManager(player->channel,(player,data)->channel.writeAndFlush(Unpooled.wrappedBuffer(data)));
        try {
            manager.attach(null);
            var listener=new ListenerTest(ListenerPriority.HIGH);
            manager.addPacketListener(listener);
            for (boolean filters:new boolean[]{false,true}) {
                PacketContainer out=manager.createPacket(PacketType.Play.Server.SYSTEM_CHAT);
                out.getChatComponents().write(0,com.comphenix.protocol.wrappers.WrappedChatComponent.fromText("test"));
                manager.sendServerPacket(null,out,filters);
                channel.runPendingTasks();
                ByteBuf sent=channel.readOutbound();
                if (sent==null || !Arrays.equals(ByteBufUtil.getBytes(sent),Packets.chat(Component.text("test"),filters)))
                    throw new AssertionError("Server injection");
                sent.release();
                PacketContainer in=manager.createPacket(PacketType.Play.Client.CHAT_COMMAND,false);
                in.getStrings().write(0,"x");
                manager.receiveClientPacket(null,in,filters);
                channel.runPendingTasks();
                ByteBuf received=channel.readInbound();
                if (filters ? received!=null : received==null || !Arrays.equals(ByteBufUtil.getBytes(received),new byte[]{7,1,120}))
                    throw new AssertionError("Client injection");
                if (received!=null) received.release();
            }
            manager.removePacketListener(listener);
            manager.addPacketListener(new ListenerTest(ListenerPriority.NORMAL) {
                public void onPacketReceiving(PacketEvent event) {
                    var packet=event.getPacket().deepClone();
                    packet.getStrings().write(0,"b");
                    manager.receiveClientPacket(null,packet,false);
                    event.setCancelled(event.getPacket().getStrings().read(0).equals("c"));
                }
            });
            for (byte first:new byte[]{97,99}) {
                channel.writeInbound(Unpooled.wrappedBuffer(new byte[]{7,1,first}));
                for (byte expected:first==97 ? new byte[]{97,98} : new byte[]{98}) {
                    ByteBuf result=channel.readInbound();
                    if (result==null || result.getByte(2)!=expected) throw new AssertionError("Inbound order");
                    result.release();
                }
                if (channel.readInbound()!=null) throw new AssertionError("Unwanted inbound packet");
            }
            if (!manager.getSendingFilterTypes().contains(PacketType.Play.Server.SYSTEM_CHAT)) throw new AssertionError();
        } finally { manager.close(); channel.finishAndReleaseAll(); }
    }
    private static void testAsync() throws Exception {
        try (var worker=Executors.newSingleThreadExecutor()) {
            var async=new NativeAsync(new com.comphenix.protocol.error.BasicErrorReporter(),null) {
                Future<?> work;
                public void enqueueSyncPacket(PacketEvent event,com.comphenix.protocol.async.AsyncMarker marker) {
                    marker.incrementProcessingDelay();
                    var copy=PacketEvent.fromSynchronous(event,marker);
                    work=worker.submit(()->{
                        if (copy.getPacket().getStrings().read(0).equals("stop")) copy.setCancelled(true);
                        else copy.getPacket().getStrings().write(0,"changed");
                        completeInbound(copy);
                        if (!copy.isCancelled()) throw new AssertionError("Duplicate inbound delivery");
                    });
                }
            };
            async.setManager(new NativeManager());
            for (String command:new String[]{"go","stop"}) {
                PacketContainer packet=new PacketContainer(PacketType.Play.Client.CHAT_COMMAND);
                packet.getStrings().write(0,command);
                var event=PacketEvent.fromClient(async,packet,null,null,true);
                event.setAsyncMarker(async.createAsyncMarker());
                var result=async.receive(event);
                async.work.get(2,TimeUnit.SECONDS);
                if (command.equals("stop") ? result!=null : !result.getStrings().read(0).equals("changed"))
                    throw new AssertionError("Async input");
            }
        }
    }
    private static java.util.Set<PacketType> select(String side,String token) {
        var input=new java.util.ArrayDeque<>(java.util.List.of("play",side,token));
        var selected=new PacketTypeParser().parseTypes(input,PacketTypeParser.DEFAULT_MAX_RANGE);
        if (!input.isEmpty()) throw new AssertionError(input);
        return selected;
    }
    public static void run() throws Exception {
        var jar=ProtocolLibrary.class.getProtectionDomain().getCodeSource();
        for (Class<?> type:java.util.List.of(ProtocolLib.class,CommandProtocol.class,CommandPacket.class,
                CommandFilter.class,CommandBase.class,PacketTypeParser.class,RangeParser.class,PacketLogging.class))
            if (!jar.equals(type.getProtectionDomain().getCodeSource())) throw new AssertionError(type);
        testAsync();
        testInjection();
        if (!select("client","BLOCK_PLACE").contains(PacketType.Play.Client.USE_ITEM_ON) ||
            !select("client","1").contains(PacketType.Play.Client.USE_ENTITY)) throw new AssertionError();
        if (!select("server","125-126").contains(PacketType.Play.Server.SYSTEM_CHAT) ||
            !select("client","USE_ITEM").contains(PacketType.Play.Client.USE_ITEM)) throw new AssertionError();
        var ranges=RangeParser.getRanges(new java.util.ArrayDeque<>(java.util.List.of("7","-","9","12")),PacketTypeParser.DEFAULT_MAX_RANGE);
        if (!ranges.equals(java.util.List.of(com.google.common.collect.Range.closed(7,9),com.google.common.collect.Range.closed(12,12))))
            throw new AssertionError(ranges);
        NativeManager manager=new NativeManager();
        ListenerTest listener=new ListenerTest(ListenerPriority.NORMAL),monitor=new ListenerTest(ListenerPriority.MONITOR);
        manager.addPacketListener(monitor); manager.addPacketListener(listener);
        manager.addPacketListener(listener);
        if (manager.getPacketListeners().size()!=2) throw new AssertionError();
        manager.start();
        EmbeddedChannel game=new EmbeddedChannel(manager.new Hook(null)),status=new EmbeddedChannel();
        status.pipeline().addLast("decoder",new ChannelInboundHandlerAdapter());
        ChannelInitializeListenerHolder.callListeners(status);
        ByteBuf hello=Unpooled.wrappedBuffer(new byte[]{0,(byte)139,6,1,65,99,(byte)221,1});
        if (!status.writeInbound(hello) || status.readInbound()!=hello) throw new AssertionError();
        hello.release();
        try (var executor=Executors.newSingleThreadExecutor()) {
            Component text=Component.text("hello");
            ByteBuf before=Unpooled.wrappedBuffer(Packets.chat(text,false));
            executor.submit(()->game.writeOutbound(before)).get(10,TimeUnit.SECONDS);
            ByteBuf after=game.readOutbound();
            if (before.refCnt()!=0 || !Arrays.equals(ByteBufUtil.getBytes(after),Packets.chat(text,true))) throw new AssertionError();
            if (!monitor.observed || listener.thread==Thread.currentThread()) throw new AssertionError();
            after.release();
            ByteBuf command=Unpooled.wrappedBuffer(new byte[]{7,1,65});
            if (game.writeInbound(command) || command.refCnt()!=0) throw new AssertionError();
            ByteBuf truncated=Unpooled.wrappedBuffer(new byte[]{7,6,65});
            if (!game.writeInbound(truncated) || game.readInbound()!=truncated || truncated.readerIndex()!=0) throw new AssertionError();
            truncated.release();
            ByteBuf unknown=Unpooled.wrappedBuffer(new byte[]{28,42});
            if (!game.writeInbound(unknown) || game.readInbound()!=unknown) throw new AssertionError();
            unknown.release();
            ByteBuf bundle=Unpooled.wrappedBuffer(new byte[]{0});
            if (!game.writeOutbound(bundle) || game.readOutbound()!=bundle) throw new AssertionError();
            bundle.release();
            status.writeOutbound(Unpooled.wrappedBuffer(new byte[]{0,2,123,125}));
            ByteBuf response=status.readOutbound();
            response.skipBytes(1);
            var ping=PacketContainer.fromPacket(PacketContainer.deserializeFromBuffer(PacketType.Status.Server.SERVER_INFO,response));
            if (ping.getServerPings().read(0).getPlayersOnline()!=42) throw new AssertionError();
            response.release();
            manager.removePacketListener(listener);
            manager.removePacketListener(monitor);
            ByteBuf ignored=Unpooled.wrappedBuffer(new byte[]{7,1,65});
            if (!game.writeInbound(ignored) || game.readInbound()!=ignored) throw new AssertionError();
            ignored.release();
        } finally { game.finishAndReleaseAll(); status.finishAndReleaseAll(); manager.close(); }
    }
}
