package nativehost;

import io.lumine.mythic.api.adapters.AbstractDirection;
import io.lumine.mythic.bukkit.*;
import io.lumine.mythic.bukkit.events.*;
import io.lumine.mythic.bukkit.utils.Events;
import io.netty.buffer.*;
import io.netty.channel.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import static nativehost.Packets.readInt;

public final class MythicChannel extends ChannelDuplexHandler {
    private static final String KEY="mythicmobs";
    private final Player player;
    private final BooleanSupplier actions;
    private MythicChannel(Player p,BooleanSupplier enabled) { player=p; actions=enabled; }
    public static void attach(Player p,BooleanSupplier enabled) {
        if (!p.isOnline()) return;
        var pipe=Packets.channel(p).pipeline();
        if (pipe.get(KEY)!=null) pipe.remove(KEY);
        if (enabled!=null) {
            pipe.addBefore("decoder",KEY,new MythicChannel(p,enabled));
            Net.check();
        }
    }

    private boolean cancelled(ByteBuf in) {
        if (readInt(in)!=41) return false;
        int status=readInt(in);
        // 26.4 inserted CANCEL_USE_ITEM before SWAP_ITEM_WITH_OFFHAND.
        if (status==7 || status<0 || status>9 || in.readableBytes()<10) return false;
        long pos=in.readLong();
        int face=in.readUnsignedByte();
        if (face>=6) return false;
        var loc=new Location(player.getWorld(),pos>>38,pos<<52>>52,pos<<26>>38);
        var action=PlayerActionPacketEvent.Action.values()[status>7 ? status-1 : status];
        var event=new PlayerActionPacketEvent(player,action,BukkitAdapter.adapt(loc),AbstractDirection.values()[face]);
        Events.call(event);
        return event.isCancelled();
    }
    @Override public void channelRead(ChannelHandlerContext ctx,Object msg) {
        if (actions.getAsBoolean() && msg instanceof ByteBuf data && cancelled(data.duplicate())) {
            data.release();
            return;
        }
        ctx.fireChannelRead(msg);
    }
    private byte[] rewrite(ByteBuf in) {
        int packet=readInt(in);
        var plugin=MythicBukkit.inst();
        if (plugin==null || !plugin.isEnabled()) return null;
        switch (packet) {
            case 79 -> {
                int count=readInt(in);
                if (count<1 || count>in.readableBytes()) return null;
                for (int i=0;i<count;i++) Events.callSync(new MythicRemoveEntityPacket(readInt(in)));
            }
            case 110 -> {
                int id=readInt(in);
                var manager=plugin.getHologramManager();
                var extra=manager==null?null:manager.getAttachedHolograms(id);
                if (extra==null || extra.isEmpty()) return null;
                int count=readInt(in);
                if (count<0 || count>in.readableBytes()) return null;
                Set<Integer> ids=new LinkedHashSet<>();
                for (int i=0;i<count;i++) ids.add(readInt(in));
                ids.addAll(extra);
                return Packets.passengers(id,ids.stream().mapToInt(Integer::intValue).toArray());
            }
            case 102 -> {
                int id=readInt(in);
                if (in.readableBytes()<4 || in.readUnsignedByte()!=0 || readInt(in)!=0) return null;
                var manager=plugin.getGlowManager();
                var glow=manager==null?null:manager.getGlowData(id);
                if (glow==null) return null;
                int offset=in.readerIndex();
                int flags=in.readUnsignedByte();
                int updated=glow.data().containsKey(player.getUniqueId()) ? flags|64 : flags&~64;
                if (flags!=updated) {
                    var bytes=new byte[in.writerIndex()];
                    in.getBytes(0,bytes);
                    bytes[offset]=(byte)updated;
                    return bytes;
                }
            }
        }
        return null;
    }
    @Override public void write(ChannelHandlerContext ctx,Object msg,ChannelPromise promise) {
        if (msg instanceof ByteBuf data && data.isReadable()) {
            byte[] updated=rewrite(data.slice());
            if (updated!=null) {
                data.release();
                msg=Unpooled.wrappedBuffer(updated);
            }
        }
        ctx.write(msg,promise);
    }
}
