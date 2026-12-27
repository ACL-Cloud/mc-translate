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
        new Format(71,Server.PLAYER_INFO_REMOVE,ClientboundPlayerInfoRemovePacket::new),
        new Format(72,Server.PLAYER_INFO,ClientboundPlayerInfoUpdatePacket::new),
        new Format(1,Server.SPAWN_ENTITY,ClientboundAddEntityPacket::new),
        new Format(79,Server.ENTITY_DESTROY,ClientboundRemoveEntitiesPacket::new),
        new Format(110,Server.MOUNT,ClientboundSetPassengersPacket::new),
        new Format(104,Server.ENTITY_VELOCITY,ClientboundSetEntityMotionPacket::new),
        new Format(129,Server.ENTITY_TELEPORT,ClientboundTeleportEntityPacket::new),
        new Format(74,Server.POSITION,ClientboundPlayerPositionPacket::new),
        new Format(86,Server.ENTITY_HEAD_ROTATION,ClientboundRotateHeadPacket::new),
        new Format(3,Server.ANIMATION,ClientboundAnimatePacket::new),
        new Format(35,Server.ENTITY_STATUS,ClientboundEntityEventPacket::new),
        new Format(55,Server.REL_ENTITY_MOVE,ClientboundMoveEntityPacket.Pos::new),
        new Format(56,Server.REL_ENTITY_MOVE_LOOK,ClientboundMoveEntityPacket.PosRot::new),
        new Format(58,Server.ENTITY_LOOK,ClientboundMoveEntityPacket.Rot::new),
        new Format(36,Server.ENTITY_POSITION_SYNC,ClientboundEntityPositionSyncPacket::new),
        new Format(102,Server.ENTITY_METADATA,ClientboundSetEntityDataPacket::new),
        new Format(105,Server.ENTITY_EQUIPMENT,ClientboundSetEquipmentPacket::new),
        new Format(61,Server.OPEN_WINDOW,ClientboundOpenScreenPacket::new),
        new Format(19,Server.WINDOW_ITEMS,ClientboundContainerSetContentPacket::new),
        new Format(21,Server.SET_SLOT,ClientboundContainerSetSlotPacket::new),
        new Format(18,Server.CLOSE_WINDOW,ClientboundContainerClosePacket::new),
        new Format(19,Client.CLOSE_WINDOW,ServerboundContainerClosePacket::new),
        new Format(9,Server.BLOCK_CHANGE,ClientboundBlockUpdatePacket::new),
        new Format(62,Server.OPEN_SIGN_EDITOR,ClientboundOpenSignEditorPacket::new),
        new Format(62,Client.UPDATE_SIGN,ServerboundSignUpdatePacket::new),
        new Format(26,Client.USE_ENTITY,ServerboundInteractPacket::new),
        new Format(67,Client.USE_ITEM,ServerboundUseItemPacket::new),
        new Format(41,Client.BLOCK_DIG,ServerboundPlayerActionPacket::new),
        new Format(66,Client.USE_ITEM_ON,ServerboundUseItemOnPacket::new),
        new Format(46,Client.ARM_ANIMATION,ServerboundSwingPacket::new),
        new Format(42,Client.ENTITY_ACTION,ServerboundPlayerCommandPacket::new),
        new Format(30,Client.POSITION,ServerboundMovePlayerPacket.Pos::new),
        new Format(31,Client.POSITION_LOOK,ServerboundMovePlayerPacket.PosRot::new),
        new Format(32,Client.LOOK,ServerboundMovePlayerPacket.Rot::new),
        new Format(18,Client.WINDOW_CLICK,ServerboundContainerClickPacket::new),
        new Format(54,Client.HELD_ITEM_SLOT,ServerboundSetCarriedItemPacket::new),
        new Format(14,Client.SETTINGS,ServerboundClientInformationPacket::new),
        new Format(15,Client.TAB_COMPLETE,ServerboundCommandSuggestionPacket::new),
        new Format(57,Client.SET_CREATIVE_SLOT,ServerboundSetCreativeModeSlotPacket::new),
        new Format(12,Client.CLIENT_COMMAND,ServerboundClientCommandPacket::new),
        new Format(24,Server.CUSTOM_CHAT_COMPLETIONS,ClientboundCustomChatCompletionsPacket::new),
        new Format(25,Server.CUSTOM_PAYLOAD,net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket::new),
        new Format(22,Client.CUSTOM_PAYLOAD,net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket::new),
        new Format(87,Server.MULTI_BLOCK_CHANGE,ClientboundSectionBlocksUpdatePacket::new),
        new Format(66,Server.ABILITIES,ClientboundPlayerAbilitiesPacket::new),
        new Format(40,Server.GAME_STATE_CHANGE,ClientboundGameEventPacket::new),
        new Format(106,Server.EXPERIENCE,ClientboundSetExperiencePacket::new),
        new Format(107,Server.UPDATE_HEALTH,ClientboundSetHealthPacket::new),
        new Format(101,Server.SCOREBOARD_DISPLAY_OBJECTIVE,ClientboundSetDisplayObjectivePacket::new),
        new Format(109,Server.SCOREBOARD_OBJECTIVE,ClientboundSetObjectivePacket::new),
        new Format(112,Server.SCOREBOARD_TEAM,ClientboundSetPlayerTeamPacket::new),
        new Format(113,Server.SCOREBOARD_SCORE,ClientboundSetScorePacket::new),
        new Format(81,Server.RESET_SCORE,ClientboundResetScorePacket::new),
        new Format(10,Server.BOSS,ClientboundBossEventPacket::new),
        new Format(16,Server.TAB_COMPLETE,ClientboundCommandSuggestionsPacket::new),
        new Format(17,Server.COMMANDS,ClientboundCommandsPacket::new),
        new Format(85,Server.RESPAWN,ClientboundRespawnPacket::new),
        new Format(7,Server.TILE_ENTITY_DATA,ClientboundBlockEntityDataPacket::new),
        new Format(120,Server.NAMED_SOUND_EFFECT,ClientboundSoundPacket::new),
        new Format(49,Server.WORLD_PARTICLES,ClientboundLevelParticlesPacket::new),
        new Format(0,PacketType.Status.Server.SERVER_INFO,net.minecraft.network.protocol.status.ClientboundStatusResponsePacket::new),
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
    Map<PacketType,Format> INDEX=FORMATS.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Format::type,f->f));
    static Format format(PacketType type) {
        Format f=INDEX.get(type);
        if (f==null) throw new IllegalArgumentException("Unmapped packet "+type.name());
        return f;
    }
    static Frame decode(PacketType type,ByteBuf b) {
        Frame frame=format(type).factory.get();
        frame.transfer(new Wire(b,true,frame));
        if (b.isReadable()) throw new IllegalArgumentException("Unexpected trailing bytes");
        return frame;
    }
    static void encode(Object frame,ByteBuf b) { ((Frame)frame).transfer(new Wire(b,false,(Frame)frame)); }
    static int wireId(PacketType t,Object handle) {
        if (handle instanceof ServerboundInteractPacket packet &&
            packet.action.getAction()==com.comphenix.protocol.wrappers.EnumWrappers.EntityUseAction.ATTACK) return 1;
        return format(t).id();
    }
    static int id(ByteBuf b,int value,boolean read) { return new Wire(b,read).v(value); }
}
