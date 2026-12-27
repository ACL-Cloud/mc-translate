package de.oliver.fancysitula.versions.v26_4.utils;

import de.oliver.fancysitula.api.packets.*;
import de.oliver.fancysitula.api.utils.FS_PacketListener;
import io.netty.buffer.*;
import io.netty.channel.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import nativehost.Packets;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

public final class PacketListenerImpl extends FS_PacketListener {
    public PacketListenerImpl(FS_ServerboundPacket.Type type) { super(type); }

    @Override public void inject(Player player) {
        var pipeline = Packets.channel(player).pipeline();
        String key = "situla-" + System.identityHashCode(this);
        if (pipeline.get(key) != null) return;
        pipeline.addBefore("decoder",key,new ChannelInboundHandlerAdapter() {
            @Override public void channelRead(ChannelHandlerContext ctx, Object msg) {
                try {
                    if (msg instanceof ByteBuf bytes) read(player,bytes.duplicate());
                } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException ignored) {
                    // The server validates malformed payloads.
                } finally { ctx.fireChannelRead(msg); }
            }
        });
    }

    private void read(Player player, ByteBuf b) throws IOException {
        if (Packets.readInt(b) != 68) return;
        int n = Packets.readInt(b);
        if (n <= 0 || n > b.readableBytes()) return;
        Key id = Key.key(b.readCharSequence(n,StandardCharsets.UTF_8).toString());
        int length = Packets.readInt(b);
        if (length != b.readableBytes() || length < 1 || length > 65536) return;
        Map<String,String> values = new HashMap<>();
        var input = new ByteBufInputStream(b);
        if (input.readByte() == 10) {
            while (input.readByte() == 8) values.put(input.readUTF(),input.readUTF());
        }
        var event = new PacketReceivedEvent(new FS_ServerboundCustomClickActionPacket(
            FS_ServerboundPacket.Type.CUSTOM_CLICK_ACTION,id,values),player);
        listeners.forEach(l -> l.accept(event));
    }
}
