package nativehost;

import io.netty.buffer.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import static nativehost.Net.*;

public final class MythicWire {
    private MythicWire() {}
    private static final List<String> PARTICLES=List.of("""
        angry_villager block block_marker bubble sulfur_bubbles noxious_gas noxious_gas_cloud geyser geyser_base
        geyser_poof geyser_plume cloud copper_fire_flame crit damage_indicator dragon_breath dripping_lava
        falling_lava landing_lava dripping_water falling_water dust dust_color_transition effect elder_guardian
        enchanted_hit enchant end_rod entity_effect explosion_emitter explosion freezing gust small_gust
        gust_emitter_large gust_emitter_small sonic_boom falling_dust firework fishing flame infested
        cherry_leaves pale_oak_leaves red_poplar_leaves orange_poplar_leaves yellow_poplar_leaves tinted_leaves
        sculk_soul sculk_charge sculk_charge_pop soul_fire_flame soul flash happy_villager composter heart
        instant_effect item vibration trail pause_mob_growth reset_mob_growth item_slime item_cobweb large_smoke
        lava mycelium note poof portal rain smoke white_smoke sneeze spit squid_ink sweep_attack totem_of_undying
        underwater splash witch bubble_pop current_down bubble_column_up nautilus dolphin campfire_cosy_smoke
        campfire_signal_smoke dripping_honey falling_honey landing_honey falling_nectar falling_spore_blossom ash
        crimson_spore warped_spore spore_blossom_air dripping_obsidian_tear falling_obsidian_tear
        landing_obsidian_tear reverse_portal white_ash small_flame snowflake dripping_dripstone_lava
        falling_dripstone_lava dripping_dripstone_water falling_dripstone_water glow_squid_ink glow wax_on
        wax_off electric_spark scrape shriek egg_crack dust_plume trial_spawner_detection
        trial_spawner_detection_ominous vault_connection dust_pillar ominous_spawning raid_omen trial_omen
        block_crumble firefly sulfur_cube_goo
        """.trim().split("\\s+"));

    private static ByteBuf packet(int id) { return varint(Unpooled.buffer(),id); }
    private static long pos(Location p) {
        return new net.minecraft.core.BlockPos(p.getBlockX(),p.getBlockY(),p.getBlockZ()).asLong();
    }
    public static byte[] collect(int id,int collector,int amount) {
        return bytes(varint(varint(varint(packet(128),id),collector),amount));
    }
    public static byte[] ticking(float rate,boolean frozen) { return bytes(packet(131).writeFloat(rate).writeBoolean(frozen)); }
    public static byte[] damage(Location l,int stage) {
        return bytes(varint(packet(6),Long.hashCode(pos(l))).writeLong(pos(l)).writeByte(stage));
    }
    public static int state(BlockData block) {
        if (block==null) return 0;
        int id=Blocks.id(block.getAsString());
        if (id>=0) return id;
        var def=Blocks.of(block.getMaterial().getKey().getKey());
        return def==null ? 0 : def.normal;
    }
    public static byte[] particle(Particle type,Object data,double x,double y,double z,int count,
                                  float dx,float dy,float dz,float speed,boolean force) {
        String key=type.getKey().getKey();
        int id=PARTICLES.indexOf(key);
        if (id<0) return null;
        ByteBuf b=varint(packet(49),id);
        switch (key) {
            case "block","block_marker","falling_dust","dust_pillar","block_crumble" ->
                varint(b,state(data instanceof BlockData block ? block : Material.STONE.createBlockData()));
            case "dust","dust_color_transition" -> {
                var dust=data instanceof Particle.DustOptions d ? d : new Particle.DustOptions(Color.RED,1);
                b.writeInt(dust.getColor().asRGB());
                if (key.equals("dust_color_transition")) b.writeInt(data instanceof Particle.DustTransition t ? t.getToColor().asRGB() : 0xffffff);
                b.writeFloat(dust.getSize());
            }
            case "entity_effect","tinted_leaves","flash" -> b.writeInt(data instanceof Color c ? c.asARGB() : -1);
            case "effect","instant_effect" -> {
                var spell=data instanceof Particle.Spell s ? s : null;
                b.writeInt(spell==null ? data instanceof Color c ? c.asARGB() : -1 : spell.getColor().asARGB());
                b.writeFloat(spell==null ? 1 : spell.getPower());
            }
            case "shriek" -> varint(b,data instanceof Number n ? n.intValue() : 0);
            case "sculk_charge","dragon_breath","current_down","bubble_column_up" -> b.writeFloat(data instanceof Number n ? n.floatValue() : 1);
            case "geyser","geyser_plume" -> b.writeInt(data instanceof Particle.Geyser g ? g.getWaterBlocks() : 1);
            case "geyser_base","geyser_poof" -> {
                var base=data instanceof Particle.GeyserBase g ? g : null;
                b.writeInt(base==null ? 1 : base.getWaterBlocks()).writeFloat(base==null ? 1 : base.getBurstImpulse());
            }
            case "item" -> {
                if (!(data instanceof ItemStack item) || item.isEmpty()) return null;
                ByteBuf raw=Unpooled.buffer();
                Packets.writeItem(raw,item);
                int amount=Packets.readInt(raw),itemId=Packets.readInt(raw);
                varint(varint(b,itemId),amount).writeBytes(raw);
            }
            case "trail" -> {
                if (!(data instanceof Particle.Trail trail)) return null;
                var end=trail.getTarget();
                b.writeDouble(end.getX()).writeDouble(end.getY()).writeDouble(end.getZ()).writeInt(trail.getColor().asRGB());
                varint(b,trail.getDuration());
            }
            case "vibration" -> {
                if (!(data instanceof Vibration vibration)) return null;
                if (vibration.getDestination() instanceof Vibration.Destination.BlockDestination block) varint(b,0).writeLong(pos(block.getLocation()));
                else if (vibration.getDestination() instanceof Vibration.Destination.EntityDestination entity)
                    varint(varint(b,1),entity.getEntity().getEntityId()).writeFloat(0);
                else return null;
                varint(b,vibration.getArrivalTime());
            }
        }
        b.writeBoolean(force).writeBoolean(force).writeDouble(x).writeDouble(y).writeDouble(z);
        b.writeFloat(dx).writeFloat(dy).writeFloat(dz).writeFloat(speed).writeFloat(speed).writeFloat(speed);
        return bytes(varint(varint(b,count),0));
    }
}
