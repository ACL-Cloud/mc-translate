package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundSetEntityDataPacket;
import java.util.*;
import de.oliver.fancysitula.api.utils.FS_GameProfile;
import nativehost.Blocks;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.block.BlockState;
import org.bukkit.inventory.ItemStack;
import org.joml.*;

public final class ClientboundSetEntityDataPacketImpl extends FS_ClientboundSetEntityDataPacket {
    public ClientboundSetEntityDataPacketImpl(int id, List<EntityData> entries) { super(id, entries); }

    @Override public Object createPacket() {
        var m = new Packets.Meta(entityId);
        for (var e : entityData) {
            Object value = e.getValue();
            if (value == null) continue;
            var key = e.getAccessor();
            boolean interaction = key.entityClassName().endsWith("Interaction");
            Number n = value instanceof Number number ? number : 0;
            switch (key.accessorFieldName()) {
                case "DATA_SHARED_FLAGS_ID" -> m.bits(0,n.intValue());
                case "DATA_AIR_SUPPLY_ID" -> m.integer(1,n.intValue());
                case "DATA_CUSTOM_NAME" -> m.optional(2,(Component)(value instanceof Optional<?> o ? o.orElse(null) : value));
                case "DATA_CUSTOM_NAME_VISIBLE" -> m.bool(3,(boolean)value);
                case "DATA_SILENT" -> m.bool(4,(boolean)value);
                case "DATA_NO_GRAVITY" -> m.bool(5,(boolean)value);
                case "DATA_POSE" -> m.pose(6,switch (value.toString()) {
                    case "FALL_FLYING" -> 1;
                    case "SLEEPING" -> 2;
                    case "SWIMMING" -> 3;
                    case "SPIN_ATTACK" -> 4;
                    case "CROUCHING" -> 5;
                    case "DYING" -> 7;
                    case "SITTING" -> 10;
                    default -> n.intValue();
                });
                case "DATA_TICKS_FROZEN" -> m.integer(7,n.intValue());
                case "DATA_TRANSFORMATION_INTERPOLATION_START_DELTA_TICKS_ID" -> m.integer(8,n.intValue());
                case "DATA_TRANSFORMATION_INTERPOLATION_DURATION_ID" -> m.integer(9,n.intValue());
                case "DATA_POS_ROT_INTERPOLATION_DURATION_ID" -> m.integer(10,n.intValue());
                case "DATA_TRANSLATION_ID", "DATA_SCALE_ID" -> {
                    var v = (Vector3fc)value;
                    m.vector(key.accessorFieldName().equals("DATA_SCALE_ID") ? 12 : 11,v.x(),v.y(),v.z());
                }
                case "DATA_LEFT_ROTATION_ID", "DATA_RIGHT_ROTATION_ID" -> {
                    var q = (Quaternionfc)value;
                    m.quaternion(key.accessorFieldName().contains("LEFT") ? 13 : 14,q.x(),q.y(),q.z(),q.w());
                }
                case "DATA_BILLBOARD_RENDER_CONSTRAINTS_ID" -> m.bits(15,n.intValue());
                case "DATA_BRIGHTNESS_OVERRIDE_ID" -> m.integer(16,n.intValue());
                case "DATA_VIEW_RANGE_ID" -> m.decimal(17,n.floatValue());
                case "DATA_SHADOW_RADIUS_ID" -> m.decimal(18,n.floatValue());
                case "DATA_SHADOW_STRENGTH_ID" -> m.decimal(19,n.floatValue());
                case "DATA_WIDTH_ID" -> m.decimal(interaction ? 8 : 20,n.floatValue());
                case "DATA_HEIGHT_ID" -> m.decimal(interaction ? 9 : 21,n.floatValue());
                case "DATA_RESPONSE_ID" -> m.bool(10,(boolean)value);
                case "DATA_GLOW_COLOR_OVERRIDE_ID" -> m.integer(22,n.intValue());
                case "DATA_TEXT_ID" -> m.component(23,(Component)value);
                case "DATA_LINE_WIDTH_ID" -> m.integer(24,n.intValue());
                case "DATA_BACKGROUND_COLOR_ID" -> m.integer(25,n.intValue());
                case "DATA_TEXT_OPACITY_ID" -> m.bits(26,n.intValue());
                case "DATA_STYLE_FLAGS_ID" -> m.bits(27,n.intValue());
                case "DATA_ITEM_STACK_ID" -> m.item(23,(ItemStack)value);
                case "DATA_BLOCK_STATE_ID" -> m.block(23,Blocks.id(((BlockState)value).getBlockData().getAsString()));
                case "DATA_PLAYER_MODE_CUSTOMISATION" -> m.bits(16,n.intValue());
                case "DATA_PLAYER_MAIN_HAND" -> m.number(15,42,value instanceof String hand ? ("left".equalsIgnoreCase(hand) ? 0 : 1) : n.intValue());
                case "DATA_IMMOVABLE" -> m.bool(18,(boolean)value);
                case "DATA_DESCRIPTION" -> m.optional(19,(Component)(value instanceof Optional<?> o ? o.orElse(null) : value));
                case "DATA_PROFILE" -> {
                    var profile = (FS_GameProfile)value;
                    var properties = profile.getProperties().values().stream()
                        .map(s -> new Packets.Skin(s.name(),s.value(),s.signature())).toList();
                    m.profile(17,profile.getUUID(),profile.getName(),properties,profile.getSkinTextureAsset(),
                        profile.getCapeTextureAsset(),profile.getElytraTextureAsset(),profile.getModelType());
                }
                case "DATA_PLAYER_ABSORPTION_ID" -> m.decimal(17,n.floatValue());
                case "DATA_SCORE_ID" -> m.integer(18,n.intValue());
                case "DATA_CLIENT_FLAGS" -> m.bits(15,n.intValue());
                case "DATA_HEALTH_ID" -> m.decimal(9,n.floatValue());
                case "DATA_LIVING_ENTITY_FLAGS" -> m.bits(8,n.intValue());
            }
        }
        return m.build();
    }
    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(),(byte[])createPacket());
    }
}
