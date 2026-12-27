package net.minecraft.network.protocol.game;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.PacketType.Play.*;
import com.comphenix.protocol.injector.netty.WirePacket;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.utility.*;
import com.comphenix.protocol.wrappers.*;
import io.netty.buffer.*;
import com.mojang.brigadier.suggestion.*;
import com.mojang.brigadier.context.StringRange;
import java.util.*;
import nativehost.Packets;
import net.kyori.adventure.text.Component;

public final class RoundTrip {
    private static final Set<PacketType> tested=new HashSet<>();
    static byte[] encode(PacketContainer p) {
        ByteBuf b=WirePacket.fromPacket(p).serialize();
        try { return ByteBufUtil.getBytes(b); } finally { b.release(); }
    }
    static void sample(PacketType type,String hex) {
        check(type,HexFormat.of().parseHex(hex.replace(" ","")));
    }
    static PacketContainer check(PacketType type,byte[] data) {
        ByteBuf b=Unpooled.wrappedBuffer(data);
        try {
            int id=Frame.id(b,0,true);
            PacketContainer p=PacketContainer.fromPacket(PacketContainer.deserializeFromBuffer(type,b));
            if (id!=p.getId() || !type.equals(p.getType()) || !Arrays.equals(data,encode(p)))
                throw new AssertionError(type.name()+" "+HexFormat.of().formatHex(data));
            tested.add(type);
            return p;
        } finally { b.release(); }
    }
    public static void main(String[] args) throws Exception {
        NativePackages.initialize();
        for (var f:Frame.FORMATS) {
            var p=new PacketContainer(f.type());
            p.getModifier().writeDefaults();
            if (f.type()==PacketType.Play.Server.ENTITY_EQUIPMENT)
                p.getSlotStackPairLists().write(0,List.of(new Pair<>(EnumWrappers.ItemSlot.HEAD,null)));
            check(f.type(),encode(p));
        }
        tested.clear();
        var location=new org.bukkit.Location(null,12.25,-2,50,45,90);
        var speed=new org.bukkit.util.Vector(0.5,-1.25,4.75);
        UUID entityId=UUID.randomUUID();
        var spawn=check(Server.SPAWN_ENTITY,Packets.add(329,entityId,org.bukkit.entity.EntityType.PLAYER,location,180,4,speed));
        spawn.getEntityTypeModifier().write(0,org.bukkit.entity.EntityType.ARMOR_STAND);
        if (!Arrays.equals(encode(spawn),Packets.add(329,entityId,org.bukkit.entity.EntityType.ARMOR_STAND,location,180,4,speed)))
            throw new AssertionError("Spawn type");
        check(Server.ENTITY_STATUS,Packets.event(300,25));
        check(Server.ANIMATION,Packets.animate(400,4));
        check(Server.ENTITY_HEAD_ROTATION,Packets.head(303,170));
        check(Server.ENTITY_TELEPORT,Packets.teleport(409,location,speed,18,true));
        check(Server.ENTITY_POSITION_SYNC,Packets.sync(24,location,180,false));
        check(Server.REL_ENTITY_MOVE,Packets.move(134,(short)-42,(short)86,(short)125,null,true));
        check(Server.REL_ENTITY_MOVE_LOOK,Packets.move(135,(short)-4,(short)0,(short)34,location,false));
        check(Server.ENTITY_LOOK,Packets.rotate(200,45,90,true));
        check(Server.GAME_STATE_CHANGE,Packets.gameEvent(3,1.0f));
        check(Server.OPEN_SIGN_EDITOR,Packets.sign(location,true));
        check(Server.WINDOW_ITEMS,Packets.content(5,150,Collections.nCopies(3,null),null));
        check(Server.SYSTEM_CHAT,Packets.chat(Component.text("hello"),true));
        if (!new SoundRef(8,null,null).name().getFullKey().equals("minecraft:ambient.cave")) throw new AssertionError();
        sample(Server.NAMED_SOUND_EFFECT,"78 8601 02 "+"00".repeat(12)+" 3f800000 40000000 0000000000000002");
        var equipment=check(Server.ENTITY_EQUIPMENT,HexFormat.of().parseHex("698c0280000500"));
        var slots=equipment.getSlotStackPairLists().read(0);
        if (slots.get(1).getFirst()!=EnumWrappers.ItemSlot.HEAD) throw new AssertionError();
        equipment.getSlotStackPairLists().write(0,List.of(slots.get(1)));
        if (!Arrays.equals(encode(equipment),HexFormat.of().parseHex("698c020500"))) throw new AssertionError();
        sample(Server.CLOSE_WINDOW,"12 8a01");
        sample(Server.CLEAR_TITLES,"0f 01");
        sample(Server.SET_ACTION_BAR_TEXT,"5a 0800026162");
        sample(Server.SET_SUBTITLE_TEXT,"73 0800026162");
        sample(Server.SET_TITLE_TEXT,"75 0800026162");
        sample(Server.SET_TITLES_ANIMATION,"76 00000001 00000002 00000003");
        sample(Server.PLAYER_LIST_HEADER_FOOTER,"7e 08000161 08000162");
        sample(Server.KICK_DISCONNECT,"21 08000161");
        sample(Server.DISGUISED_CHAT,"22 08000161 01 08000162 01 08000163");
        sample(Server.CHAT,"43 03 "+"01".repeat(16)+" 02 00 026162 "+"00".repeat(16)+" 01 02 01 08000163 02 01 0000000000000001 03 08000164 00");
        sample(Server.CUSTOM_PAYLOAD,"19 03613a62 00ff");
        sample(Server.POSITION,"4a 8a01 "+"00".repeat(48)+" 3f800000 40000000 00000003");
        sample(Server.UPDATE_HEALTH,"6b 41a00000 12 3f800000");
        sample(Server.EXPERIENCE,"6a 3f000000 02 8301");
        sample(Server.ABILITIES,"42 0b 3f800000 40000000");
        sample(Server.MULTI_BLOCK_CHANGE,"57 ffffffff00000001 02 8020 8f40");
        sample(Server.RESPAWN,"55 01 03613a62 02 01 01 01 03613a63 0000000000000000 05 40 02");
        sample(Server.BOSS,"0a "+"01".repeat(16)+" 00 08000161 3f000000 03 04 05");
        sample(Server.CUSTOM_CHAT_COMPLETIONS,"18 00 02 024061 024062");
        var tab=check(Server.TAB_COMPLETE,HexFormat.of().parseHex("1004020101036162630108000161"));
        var suggestions=tab.getSpecificModifier(Suggestions.class);
        var first=suggestions.read(0).getList().getFirst();
        if (!first.getTooltip().getString().equals("a") || first.getRange().getEnd()!=3) throw new AssertionError();
        var range=StringRange.between(1,5);
        suggestions.write(0,new Suggestions(range,List.of(new Suggestion(range,"b"))));
        if (!Arrays.equals(encode(tab),new byte[]{16,4,1,4,1,1,98,0})) throw new AssertionError();
        byte[] dust=HexFormat.of().parseHex("3115001234563f8000000100"+"00".repeat(48)+"850100");
        var particles=check(Server.WORLD_PARTICLES,dust);
        var options=(org.bukkit.Particle.DustOptions)particles.getNewParticles().read(0).getData();
        if (options.getColor().asRGB()!=0x123456 || options.getSize()!=1) throw new AssertionError();
        sample(Server.WORLD_PARTICLES,"31 3a 02 01 00 00 0100 "+"00".repeat(48)+" 0100");
        sample(PacketType.Status.Server.SERVER_INFO,"00 04 7b20207d");
        sample(Client.CHAT_COMMAND,"07 026869");
        sample(Client.CHAT,"09 026869 "+"00".repeat(16)+" 01 "+"33".repeat(256)+" 03 000001 2a");
        sample(Client.USE_ENTITY,"01 8201");
        sample(Client.USE_ITEM,"43 01 07 3f800000 40000000");
        sample(Client.USE_ITEM_ON,"42 01 0000000000000000 03 3f000000 00000000 3f000000 01 00 02");
        sample(Client.ARM_ANIMATION,"2e");
        sample(Client.ENTITY_ACTION,"2a 03 02 04");
        sample(Client.POSITION,"1e "+"01".repeat(24)+" 03");
        sample(Client.LOOK,"20 3f800000 40000000 02");
        sample(Client.CLOSE_WINDOW,"13 32");
        sample(Client.HELD_ITEM_SLOT,"36 0004");
        sample(Client.SETTINGS,"0e 05656e5f7573 10 01 01 7f 01 00 01 02");
        sample(Client.TAB_COMPLETE,"0f 04 022f61");
        sample(Client.CUSTOM_PAYLOAD,"16 03613a62 01ff");
        sample(Client.SET_CREATIVE_SLOT,"39 0005 00");
        sample(Client.CLIENT_COMMAND,"0c 01");
        check(PacketType.Play.Client.UPDATE_SIGN,new byte[]{62,0,0,0,0,0,0,0,0,1,65,0,0,0,1});
        check(PacketType.Play.Client.WINDOW_CLICK,new byte[]{18,2,1,0,4,0,0,1,0,4,1,3,2,1,4,1,2,3,4,0,0});
        var interaction=check(Client.USE_ENTITY,new byte[]{26,24,1,0,1});
        interaction.getHands().write(0,EnumWrappers.Hand.MAIN_HAND);
        if (!Arrays.equals(encode(interaction),new byte[]{26,24,0,0,1})) throw new AssertionError();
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
        if (meta.getWatchableCollectionModifier().read(0).get(0).getIndex()!=0) throw new AssertionError();
        byte[] expected=encode(meta);
        meta.getWatchableCollectionModifier().write(0,watcher.deepClone().getWatchableObjects());
        if (!Arrays.equals(expected,encode(meta))) throw new AssertionError();
        meta.getDataValueCollectionModifier().write(0,watcher.toDataValueCollection());
        if (!Arrays.equals(expected,encode(meta))) throw new AssertionError();
        var change=check(Server.BLOCK_CHANGE,Packets.block(new org.bukkit.Location(null,-12,-30,345),753));
        change.getBlockPositionModifier().write(0,new BlockPosition(12,65,-40));
        if (!Arrays.equals(encode(change),Packets.block(new org.bukkit.Location(null,12,65,-40),753))) throw new AssertionError();
        var slot=check(Server.SET_SLOT,Packets.slot(2,132,5,null));
        slot.getItemModifier().write(0,null);
        slot.getIntegers().write(2,9);
        if (!Arrays.equals(encode(slot),Packets.slot(2,132,9,null))) throw new AssertionError();
        check(PacketType.Play.Server.OPEN_WINDOW,Packets.screen(3,6,Component.text("Test")));
        UUID id=UUID.randomUUID();
        check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(1).profile(12,id,"Alex",List.of(),"skin",null,null,"slim").build());
        check(PacketType.Play.Server.ENTITY_METADATA,new Packets.Meta(2).profile(12,null,"Bob",List.of(),null,null,null,null).build());
        for (int action=0;action<10;action++) {
            byte[] dig=new byte[12]; dig[0]=41; dig[1]=(byte)action;
            var packet=check(PacketType.Play.Client.BLOCK_DIG,dig);
            if (action==3 && packet.getPlayerDigTypes().read(0)!=EnumWrappers.PlayerDigType.STOP_DESTROY_BLOCK) throw new AssertionError();
        }
        var partial=new WrappedGameProfile((UUID)null,"Alex");
        if (partial.isComplete()) throw new AssertionError();
        partial.getProperties().put("textures",new WrappedSignedProperty("textures","value","signature"));
        var complete=WrappedGameProfile.fromHandle(partial.withId(id.toString()).getHandle());
        if (!complete.isComplete() || !complete.getProperties().get("textures").iterator().next().hasSignature()) throw new AssertionError();
        var profile=new Packets.Profile(id,"Alex",List.of(new Packets.Skin("textures","value","signature")),2,true,400,Component.text("A"),7,true);
        var info=check(PacketType.Play.Server.PLAYER_INFO,Packets.info(255,List.of(profile)));
        if (info.getPlayerInfoDataLists().read(1).get(0).getLatency()!=400) throw new AssertionError();
        var entry=info.getPlayerInfoDataLists().read(1).getFirst();
        if (!MinecraftReflection.getPlayerInfoDataClass().isInstance(PlayerInfoData.getConverter().getGeneric(entry))) throw new AssertionError();
        info.getPlayerInfoDataLists().write(1,List.of(new PlayerInfoData(id,50,true,entry.getGameMode(),entry.getProfile(),entry.getDisplayName(),true,7,null)));
        if (info.deepClone().getPlayerInfoDataLists().read(1).getFirst().getLatency()!=50) throw new AssertionError();
        check(PacketType.Play.Server.PLAYER_INFO_REMOVE,Packets.forget(List.of(id)));
        check(PacketType.Play.Server.ENTITY_DESTROY,Packets.remove(1,151,35));
        check(PacketType.Play.Server.MOUNT,Packets.passengers(501,12,23));
        check(PacketType.Play.Server.ENTITY_VELOCITY,Packets.velocity(256,new org.bukkit.util.Vector(1.25,-2,7)));
        var chat=check(PacketType.Play.Server.SYSTEM_CHAT,Packets.chat(Component.text("été"),false));
        if (!MinecraftReflection.getIChatBaseComponentClass().isInstance(chat.getModifier().read(0))) throw new AssertionError();
        var serializer=WrappedDataWatcher.Registry.get(MinecraftReflection.getIChatBaseComponentClass(),true);
        var value=new WrappedDataValue(2,serializer,Optional.of(chat.getModifier().read(0)));
        if (!(((Optional<?>)value.getValue()).orElseThrow() instanceof WrappedChatComponent)) throw new AssertionError();
        chat.getChatComponents().write(0,WrappedChatComponent.fromText("ok"));
        chat.getBooleans().write(0,true);
        if (!Arrays.equals(encode(chat),Packets.chat(Component.text("ok"),true))) throw new AssertionError();
        var constructed=com.comphenix.protocol.injector.PacketConstructor.DEFAULT.withPacket(Server.SYSTEM_CHAT,new Object[0])
            .createPacket(WrappedChatComponent.fromText("ok"),true);
        if (!Arrays.equals(encode(constructed),encode(chat))) throw new AssertionError();
        var codec=com.comphenix.protocol.injector.packet.PacketRegistry.getStreamCodec(constructed.getHandle().getClass());
        ByteBuf stream=Unpooled.buffer();
        try {
            codec.encode(stream,constructed.getHandle());
            if (!Arrays.equals(encode(PacketContainer.fromPacket(codec.decode(stream))),encode(chat))) throw new AssertionError();
        } finally { stream.release(); }
        com.comphenix.protocol.ListenerTest.run();
        for (var f:Frame.FORMATS) if (!tested.contains(f.type())) throw new AssertionError("Missing sample "+f.type().name());
        System.out.println(tested.size()+" independent samples and "+Frame.FORMATS.size()+" construction round trips OK");
    }
}
