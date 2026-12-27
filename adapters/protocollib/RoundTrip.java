package net.minecraft.network.protocol.game;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.utility.*;
import com.comphenix.protocol.wrappers.*;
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
        for (var f:Frame.FORMATS) {
            var p=new PacketContainer(f.type());
            if (f.type()==PacketType.Play.Server.ENTITY_EQUIPMENT)
                p.getSlotStackPairLists().write(0,List.of(new Pair<>(EnumWrappers.ItemSlot.HEAD,null)));
            check(f.type(),encode(p));
        }
        check(PacketType.Play.Client.UPDATE_SIGN,new byte[]{62,0,0,0,0,0,0,0,0,1,65,0,0,0,1});
        check(PacketType.Play.Client.WINDOW_CLICK,new byte[]{18,2,1,0,4,0,0,1,0,4,1,3,2,1,4,1,2,3,4,0,0});
        check(PacketType.Play.Client.USE_ENTITY,new byte[]{26,24,1,0,1});
        byte[] move=new byte[34]; move[0]=31; move[33]=3; check(PacketType.Play.Client.POSITION_LOOK,move);
        byte[] tag={10,8,0,1,97,0,1,98,0};
        var block=check(PacketType.Play.Server.TILE_ENTITY_DATA,Packets.blockEntity(new org.bukkit.Location(null,1,2,3),4,tag));
        var nbt=(com.comphenix.protocol.wrappers.nbt.NbtCompound)block.getNbtModifier().read(0);
        nbt.put("a","c"); tag[7]=99;
        if (!Arrays.equals(encode(block),Packets.blockEntity(new org.bukkit.Location(null,1,2,3),4,tag))) throw new AssertionError();
        check(PacketType.Play.Server.SCOREBOARD_SCORE,new byte[]{113,0,0,1,0,1,1,10,1,0,1,98,1,0});
        var title=Component.text("Team");
        check(PacketType.Play.Server.SCOREBOARD_TEAM,Packets.team("blue",0,new Packets.Team(title,title,title,2,1,6,3),List.of("Alex","Bob")));
        check(PacketType.Play.Server.SCOREBOARD_SCORE,Packets.score("Alex","time",300,title));
        check(PacketType.Play.Server.SCOREBOARD_OBJECTIVE,Packets.objective("time",0,title,1));
        check(PacketType.Play.Server.SCOREBOARD_DISPLAY_OBJECTIVE,Packets.display(2,"time"));
        check(PacketType.Play.Server.RESET_SCORE,Packets.resetScore("Alex",null));
        check(PacketType.Play.Server.NAMED_SOUND_EFFECT,Packets.sound("minecraft:ambient.cave",2,new org.bukkit.Location(null,4,5,6),1,0.5f,42));
        check(PacketType.Play.Server.COMMANDS,new byte[]{17,2,0,1,1,2,0,1,97,24,1,0,0,0,10,0});
        var watcher=new WrappedDataWatcher();
        check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(344).pose(6,5).longValue(9,123456789012L).vector(12,1,2,-3).build());
        watcher.setByte(0,(byte)64,true);
        watcher.setOptionalChatComponent(2,Optional.of(WrappedChatComponent.fromText("hey")),true);
        watcher.setBoolean(3,true,false);
        var meta=check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(222).bits(0,64).optional(2,Component.text("hey")).bool(3,true).build());
        byte[] expected=encode(meta);
        meta.getDataValueCollectionModifier().write(0,watcher.toDataValueCollection());
        if (!Arrays.equals(expected,encode(meta))) throw new AssertionError();
        check(PacketType.Play.Server.BLOCK_CHANGE,Packets.block(new org.bukkit.Location(null,-12,-30,345),753));
        check(PacketType.Play.Server.SET_SLOT,Packets.slot(2,132,5,null));
        check(PacketType.Play.Server.OPEN_WINDOW,Packets.screen(3,6,Component.text("Test")));
        UUID id=UUID.randomUUID();
        check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(1).profile(12,id,"Alex",List.of(),"skin",null,null,"slim").build());
        check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(2).profile(12,null,"Bob",List.of(),null,null,null,null).build());
        for (int action=0;action<10;action++) {
            byte[] dig=new byte[12]; dig[0]=41; dig[1]=(byte)action;
            var packet=check(PacketType.Play.Client.BLOCK_DIG,dig);
            if (action==3 && packet.getPlayerDigTypes().read(0)!=EnumWrappers.PlayerDigType.STOP_DESTROY_BLOCK) throw new AssertionError();
        }
        var profile=new Packets.Profile(id,"Alex",List.of(new Packets.Skin("textures","value","signature")),2,true,400,Component.text("A"),7,true);
        var info=check(PacketType.Play.Server.PLAYER_INFO,Packets.info(255,List.of(profile)));
        if (info.getPlayerInfoDataLists().read(1).get(0).getLatency()!=400) throw new AssertionError();
        check(PacketType.Play.Server.PLAYER_INFO_REMOVE,Packets.forget(List.of(id)));
        check(PacketType.Play.Server.ENTITY_DESTROY,Packets.remove(1,151,35));
        check(PacketType.Play.Server.MOUNT,Packets.passengers(501,12,23));
        check(PacketType.Play.Server.ENTITY_VELOCITY,Packets.velocity(256,new org.bukkit.util.Vector(1.25,-2,7)));
        var chat=check(PacketType.Play.Server.SYSTEM_CHAT,Packets.chat(Component.text("été"),false));
        chat.getChatComponents().write(0,WrappedChatComponent.fromText("ok"));
        chat.getBooleans().write(0,true);
        if (!Arrays.equals(encode(chat),Packets.chat(Component.text("ok"),true))) throw new AssertionError();
        com.comphenix.protocol.ListenerTest.run();
        System.out.println(Frame.FORMATS.size()+" round trips OK");
    }
}
