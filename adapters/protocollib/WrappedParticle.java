package com.comphenix.protocol.wrappers;

import io.netty.buffer.*;
import com.comphenix.protocol.injector.netty.WirePacket;
import java.util.*;
import org.bukkit.Particle;

public class WrappedParticle<T> {
    private static final List<String> NAMES=List.of("""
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
    private final int id;
    private final T data;
    private WrappedParticle(int id,T data) { this.id=id; this.data=data; }
    public Particle getParticle() {
        for (Particle p:Particle.values()) if (p.getKey().getKey().equals(NAMES.get(id))) return p;
        return null;
    }
    @SuppressWarnings("unchecked")
    public T getData() {
        if (!(data instanceof byte[] bytes)) return data;
        ByteBuf b=Unpooled.wrappedBuffer(bytes);
        try {
            return (T)switch(id) {
                case 1,2,37,121,125 -> org.bukkit.Bukkit.createBlockData(nativehost.Blocks.text(nativehost.Packets.readInt(b)));
                case 15,49,83,84 -> b.readFloat();
                case 21 -> new Particle.DustOptions(org.bukkit.Color.fromRGB(b.readInt()&0xffffff),b.readFloat());
                case 22 -> new Particle.DustTransition(org.bukkit.Color.fromRGB(b.readInt()&0xffffff),
                    org.bukkit.Color.fromRGB(b.readInt()&0xffffff),b.readFloat());
                case 7,10,28,47,53 -> org.bukkit.Color.fromARGB(b.readInt());
                case 58 -> {
                    int type=nativehost.Packets.readInt(b),amount=nativehost.Packets.readInt(b);
                    ByteBuf plain=Unpooled.buffer();
                    try {
                        WirePacket.writeVarInt(plain,amount);
                        WirePacket.writeVarInt(plain,type);
                        plain.writeBytes(b);
                        yield nativehost.Items.read(plain);
                    } finally { plain.release(); }
                }
                case 115 -> nativehost.Packets.readInt(b);
                default -> bytes.clone();
            };
        } finally { b.release(); }
    }
    public Object getHandle() { return this; }
    public static WrappedParticle fromHandle(Object o) { return (WrappedParticle)o; }
    public static <T> WrappedParticle<T> create(Particle particle,T data) {
        int id=NAMES.indexOf(particle.getKey().getKey());
        if (id<0) throw new IllegalArgumentException(particle.name());
        return new WrappedParticle<>(id,data);
    }
    static WrappedParticle<?> wire(int id,byte[] bytes) {
        if (id<0 || id>=NAMES.size()) throw new IllegalArgumentException("Invalid particle id");
        return new WrappedParticle<>(id,bytes.length==0 ? null : bytes);
    }
    int wireId() { return id; }
    byte[] wireData() {
        if (data==null) return new byte[0];
        if (data instanceof byte[] bytes) return bytes;
        ByteBuf b=Unpooled.buffer();
        try {
            if (data instanceof org.bukkit.inventory.ItemStack item) {
                ByteBuf plain=Unpooled.buffer();
                try {
                    nativehost.Packets.writeItem(plain,item);
                    int amount=nativehost.Packets.readInt(plain);
                    if (amount<=0) throw new IllegalArgumentException("Empty particle item");
                    WirePacket.writeVarInt(b,nativehost.Packets.readInt(plain));
                    WirePacket.writeVarInt(b,amount);
                    b.writeBytes(plain);
                } finally { plain.release(); }
            } else if (data instanceof Particle.DustOptions dust) {
                b.writeInt(dust.getColor().asRGB());
                if (dust instanceof Particle.DustTransition transition) b.writeInt(transition.getToColor().asRGB());
                b.writeFloat(dust.getSize());
            } else if (data instanceof Float n) b.writeFloat(n);
            else if (data instanceof org.bukkit.Color color) b.writeInt(color.asARGB());
            else if (data instanceof Integer n) WirePacket.writeVarInt(b,n);
            else if (data instanceof org.bukkit.block.data.BlockData block)
                WirePacket.writeVarInt(b,nativehost.Blocks.id(block.getAsString()));
            else throw new IllegalArgumentException("Unsupported particle options");
            return ByteBufUtil.getBytes(b);
        } finally { b.release(); }
    }
}
