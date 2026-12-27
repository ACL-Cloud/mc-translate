package nativehost;

import com.google.gson.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.plugin.Plugin;
import java.util.function.BiPredicate;
import org.bukkit.util.Vector;

/** Play payloads for protocol 779, before framing and compression. */
public final class Packets {
    private static final AtomicInteger NEXT = new AtomicInteger(Integer.MAX_VALUE / 2);
    public static int nextId() {
        return NEXT.getAndUpdate(i -> {
            if (i < 0) throw new IllegalStateException("Entity IDs exhausted");
            return i + 1;
        });
    }

    public static Channel channel(Player p) {
        return Net.handle((NPlayer)p).connection.connection.channel;
    }
    public static void send(Player p, byte[] packet) {
        if (p.isOnline()) channel(p).writeAndFlush(new Net.Raw(packet));
    }
    public static void bundle(Player p, List<byte[]> packets) {
        if (packets.isEmpty() || !p.isOnline()) return;
        Channel c = channel(p);
        c.eventLoop().execute(() -> {
            Net.Raw delimiter = new Net.Raw(new byte[]{0});
            c.write(delimiter);
            for (byte[] packet : packets) c.write(new Net.Raw(packet));
            c.writeAndFlush(delimiter);
        });
    }

    // The host decoder consumes the buffer. Observe a duplicate before it runs.
    public static void clicks(Player p, String key, BiConsumer<Integer,Boolean> handler) {
        if (!p.isOnline()) return;
        ChannelPipeline pipe = channel(p).pipeline();
        if (pipe.get(key) != null) pipe.remove(key);
        if (handler == null) return;
        pipe.addBefore("decoder", key, new ChannelInboundHandlerAdapter() {
            @Override public void channelRead(ChannelHandlerContext ctx, Object msg) {
                try {
                    if (msg instanceof ByteBuf data) {
                        ByteBuf in = data.duplicate();
                        int action = readInt(in);
                        if (action == 1 || action == 26) {
                            int id = readInt(in);
                            if (id >= 0 && (action == 1 || readInt(in) == 0)) handler.accept(id, action == 1);
                        }
                    }
                } finally { ctx.fireChannelRead(msg); }
            }
        });
        Net.check();
    }
    public static void watchScreen(Player player, String key, BiConsumer<Integer,Integer> listener) {
        ChannelPipeline pipe = channel(player).pipeline();
        if (pipe.get(key) != null) pipe.remove(key);
        if (listener == null) return;
        pipe.addBefore("encoder",key,new ChannelOutboundHandlerAdapter() {
            @Override public void write(ChannelHandlerContext ctx,Object msg,ChannelPromise promise) {
                if (msg instanceof ByteBuf data) {
                    ByteBuf in = data.duplicate();
                    if (readInt(in) == 61) listener.accept(readInt(in), readInt(in));
                }
                ctx.write(msg,promise);
            }
        });
        Net.check();
    }
    public static int readInt(ByteBuf b) {
        int value = 0;
        for (int shift = 0; shift < 32 && b.isReadable(); shift += 7) {
            int n = b.readUnsignedByte();
            value |= (n & 127) << shift;
            if (n < 128) return value;
        }
        return -1;
    }

    private final ByteBuf b = Unpooled.buffer();
    private Packets(int id) { v(id); }
    private Packets v(int i) { Net.varint(b,i); return this; }
    private Packets u(int i) { b.writeByte(i); return this; }
    private Packets flag(boolean value) { b.writeBoolean(value); return this; }
    private Packets str(String s) { Net.str(b,s); return this; }
    private Packets uuid(UUID id) { Net.uuid(b,id); return this; }
    private Packets angle(float a) { return u((int)Math.floor(a * 256.0 / 360)); }
    private Packets xyz(Location l) { b.writeDouble(l.getX()).writeDouble(l.getY()).writeDouble(l.getZ()); return this; }
    private Packets pos(Location l) {
        b.writeLong(((long)l.getBlockX() << 38) | ((l.getBlockZ() & 0x3ffffffL) << 12) | (l.getBlockY() & 4095));
        return this;
    }
    private Packets text(Component c) {
        return tagValue(JsonParser.parseString(Convert.json(c == null ? Component.empty() : c)));
    }
    public static byte[] dialog(JsonObject dialog) { return new Packets(144).v(0).tagValue(dialog).done(); }
    public static byte[] clearDialog() { return new Packets(143).done(); }
    private Packets tagValue(JsonElement json) {
        try {
            b.writeByte(tag(json));
            nbt(new ByteBufOutputStream(b), json);
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return this;
    }
    private Packets optional(Component c) { flag(c != null); return c == null ? this : text(c); }
    private static int tag(JsonElement e) {
        if (e.isJsonObject()) return 10;
        if (e.isJsonArray()) return 9;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) return 1;
        if (p.isString()) return 8;
        return p.getAsDouble() == p.getAsInt() ? 3 : 6;
    }
    private static void nbt(DataOutput out, JsonElement e) throws IOException {
        switch (tag(e)) {
            case 1 -> out.writeBoolean(e.getAsBoolean());
            case 3 -> out.writeInt(e.getAsInt());
            case 6 -> out.writeDouble(e.getAsDouble());
            case 8 -> out.writeUTF(e.getAsString());
            case 9 -> {
                JsonArray a = e.getAsJsonArray();
                int type = a.size() == 0 ? 0 : tag(a.get(0));
                for (JsonElement x : a) if (tag(x) != type) type = 10;
                out.writeByte(type);
                out.writeInt(a.size());
                for (JsonElement x : a) {
                    if (tag(x) == type) nbt(out,x);
                    else {
                        // Heterogeneous NBT lists wrap scalars in unnamed compound entries.
                        out.writeByte(tag(x)); out.writeUTF(""); nbt(out,x); out.writeByte(0);
                    }
                }
            }
            case 10 -> {
                for (var entry : e.getAsJsonObject().entrySet()) {
                    JsonElement x = entry.getValue();
                    if (x.isJsonNull()) continue;
                    out.writeByte(tag(x)); out.writeUTF(entry.getKey()); nbt(out,x);
                }
                out.writeByte(0);
            }
        }
    }
    private byte[] done() { return Net.bytes(b); }

    private static final List<String> TYPES = List.of((
        "acacia_boat acacia_chest_boat allay area_effect_cloud armadillo armor_stand arrow axolotl bamboo_chest_raft " +
        "bamboo_raft bat bee birch_boat birch_chest_boat blaze block_display bogged breeze " +
        "breeze_wind_charge camel camel_husk cat cave_spider cherry_boat cherry_chest_boat chest_minecart chicken " +
        "cod copper_golem command_block_minecart cow creaking creeper cushion dark_oak_boat dark_oak_chest_boat " +
        "dolphin donkey dragon_fireball drowned egg elder_guardian enderman endermite ender_dragon " +
        "ender_pearl end_crystal evoker evoker_fangs experience_bottle experience_orb eye_of_ender falling_block fireball " +
        "firework_rocket fox frog frostbite furnace_minecart ghast happy_ghast giant glow_item_frame " +
        "glow_squid goat guardian hoglin hopper_minecart horse husk ice_ball illusioner " +
        "interaction iron_golem item item_display item_frame jungle_boat jungle_chest_boat leash_knot lightning_bolt " +
        "llama llama_spit magma_cube mangrove_boat mangrove_chest_boat mannequin marker minecart mooshroom " +
        "mule nautilus oak_boat oak_chest_boat ocelot ominous_item_spawner painting pale_oak_boat pale_oak_chest_boat " +
        "panda parched parrot phantom pig piglin piglin_brute pillager polar_bear " +
        "poplar_boat poplar_chest_boat splash_potion lingering_potion pufferfish rabbit ravager salmon sheep " +
        "shulker shulker_bullet silverfish skeleton skeleton_horse slime small_fireball sniffer snowball " +
        "snow_golem spawner_minecart spectral_arrow spider spruce_boat spruce_chest_boat squid stray strider " +
        "sulfur_cube tadpole text_display tnt tnt_minecart trader_llama trident tropical_fish turtle " +
        "vex villager vindicator wandering_trader warden wind_charge witch wither wither_skeleton " +
        "wither_skull wolf zoglin zombie zombie_horse zombie_nautilus zombie_villager zombified_piglin player " +
        "fishing_bobber").split(" "));
    public static int type(EntityType type) {
        String key = type.getKey().getKey();
        int i = TYPES.indexOf(key);
        if (i < 0) throw new IllegalArgumentException(key);
        return i;
    }
    public static void writeMotion(ByteBuf out, Vector speed) {
        Packets packet = new Packets(0);
        packet.motion(speed);
        out.writeBytes(packet.b,1,packet.b.writerIndex()-1);
    }
    public static void writeText(ByteBuf out, Component value) {
        Packets packet = new Packets(0);
        packet.text(value);
        out.writeBytes(packet.b,1,packet.b.writerIndex()-1);
    }
    private void motion(Vector speed) {
        double[] a = speed == null ? new double[3] : new double[]{speed.getX(), speed.getY(), speed.getZ()};
        double max = 0;
        for (int i=0; i<3; i++) {
            a[i] = Double.isNaN(a[i]) ? 0 : Math.clamp(a[i], -17179869183d, 17179869183d);
            max = Math.max(max, Math.abs(a[i]));
        }
        if (max < 1d/32766) { u(0); return; }
        long scale = (long)Math.ceil(max);
        long bits = (scale & 3) | (scale > 3 ? 4 : 0);
        for (int i=0; i<3; i++) bits |= Math.round((a[i]/scale + 1)*16383) << (3+15*i);
        b.writeShortLE((int)bits).writeInt((int)(bits >>> 16));
        if (scale > 3) v((int)(scale >>> 2));
    }
    public static byte[] add(int id, UUID uuid, EntityType type, Location at, float head, int data, Vector speed) {
        Packets p = new Packets(1).v(id).uuid(uuid).v(type(type)).xyz(at);
        p.motion(speed);
        return p.angle(at.getPitch()).angle(at.getYaw()).angle(head).v(data).done();
    }
    private byte[] ids(int[] ids) { v(ids.length); for (int id : ids) v(id); return done(); }
    public static byte[] remove(int... ids) { return new Packets(79).ids(ids); }
    public static byte[] passengers(int vehicle, int... riders) { return new Packets(110).v(vehicle).ids(riders); }
    public static byte[] velocity(int id, Vector speed) {
        Packets p = new Packets(104).v(id); p.motion(speed); return p.done();
    }
    public static byte[] teleport(int id, Location l, Vector delta, int flags, boolean ground) {
        Packets p = new Packets(129).v(id).xyz(l);
        if (delta == null) p.b.writeZero(24);
        else p.b.writeDouble(delta.getX()).writeDouble(delta.getY()).writeDouble(delta.getZ());
        p.b.writeFloat(l.getYaw()).writeFloat(l.getPitch()).writeInt(flags);
        return p.flag(ground).done();
    }
    public static byte[] sync(int id, Location l, float head, boolean ground) {
        Packets p = new Packets(36).v(id).v(0).xyz(l);
        p.b.writeFloat(l.getYaw()).writeFloat(l.getPitch()).writeFloat(head);
        return p.flag(ground).done();
    }
    public static byte[] move(int id, short dx, short dy, short dz, Location look, boolean ground) {
        Packets p = new Packets(look == null ? 55 : 56).v(id).flag(ground);
        p.b.writeShort(dx).writeShort(dy).writeShort(dz);
        if (look != null) p.angle(look.getYaw()).angle(look.getPitch());
        return p.done();
    }
    public static byte[] rotate(int id, float yaw, float pitch, boolean ground) {
        return new Packets(58).v(id).flag(ground).angle(yaw).angle(pitch).done();
    }
    public static byte[] head(int id, float yaw) { return new Packets(86).v(id).angle(yaw).done(); }
    public static byte[] animate(int id, int action) { return new Packets(3).v(id).u(action).done(); }
    public static byte[] swing(int id, boolean off) { return new Packets(124).v(id).flag(off).v(1).v(6).done(); }
    private static volatile boolean bridgeItems = true;
    private void item(ItemStack stack) {
        if (stack == null || stack.isEmpty()) { v(0); return; }
        var meta = stack.getItemMeta();
        boolean map = meta instanceof org.bukkit.inventory.meta.MapMeta mm && mm.hasMapId();
        var profile = meta instanceof org.bukkit.inventory.meta.SkullMeta skull ? skull.getPlayerProfile() : null;
        boolean model = meta != null && meta.hasItemModel();
        boolean custom = meta != null && meta.hasCustomModelDataComponent();
        int extra = (profile == null ? 0 : 1) + (model ? 1 : 0) + (custom ? 1 : 0);
        // Convert.item does not carry the map ID, and older hosts lack item.write.
        if (bridgeItems && !map) {
            try {
                if (extra == 0) Items.write(b,stack);
                else {
                    ByteBuf base = Unpooled.buffer();
                    try {
                        Items.write(base,stack);
                        int amount = readInt(base);
                        if (amount <= 0) { v(0); return; }
                        v(amount).v(readInt(base)).v(readInt(base)+extra).v(readInt(base));
                        b.writeBytes(base);
                        extras(meta,profile,model,custom);
                    } finally { base.release(); }
                }
                return;
            }
            catch (IllegalStateException ex) {
                if (!ex.getMessage().contains("operation item.write is not supported")) throw ex;
                bridgeItems = false;
            }
        }
        int type = fallbackItem(stack.getType().getKey().getKey());
        if (type < 0) { v(0); return; }
        if (meta == null) { v(stack.getAmount()).v(type).v(0).v(0); return; }
        int damage = meta instanceof org.bukkit.inventory.meta.Damageable dm ? dm.getDamage() : 0;
        var lore = meta.lore();
        int count = (map ? 1 : 0) + (damage > 0 ? 1 : 0) + (meta.hasDisplayName() ? 1 : 0)
            + (lore != null ? 1 : 0) + (meta.hasEnchantmentGlintOverride() || meta.hasEnchants() ? 1 : 0);
        v(stack.getAmount()).v(type).v(count+extra).v(0);
        extras(meta,profile,model,custom);
        if (damage > 0) v(3).v(damage);
        if (meta.hasDisplayName()) v(6).text(meta.displayName());
        if (lore != null) { v(11).v(lore.size()); lore.forEach(this::text); }
        if (meta.hasEnchantmentGlintOverride() || meta.hasEnchants())
            v(21).flag(!meta.hasEnchantmentGlintOverride() || meta.getEnchantmentGlintOverride());
        if (map) v(49).v(((org.bukkit.inventory.meta.MapMeta)meta).getMapId());
    }
    private void extras(org.bukkit.inventory.meta.ItemMeta meta, com.destroystokyo.paper.profile.PlayerProfile profile, boolean model, boolean custom) {
        if (profile != null) v(73).profileData(profile.getId(),profile.getName(),profile.getProperties().stream()
            .map(x -> new Skin(x.getName(),x.getValue(),x.getSignature())).toList(),null,null,null,null);
        if (model) v(10).str(meta.getItemModel().toString());
        if (custom) {
            var data = meta.getCustomModelDataComponent();
            v(17).v(data.getFloats().size()); data.getFloats().forEach(b::writeFloat);
            v(data.getFlags().size()); data.getFlags().forEach(b::writeBoolean);
            v(data.getStrings().size()); data.getStrings().forEach(this::str);
            v(data.getColors().size()); data.getColors().forEach(c -> b.writeInt(c.asARGB()));
        }
    }
    private static int fallbackItem(String name) {
        int split = name.indexOf('_');
        if (split > 0) {
            String material = name.substring(0,split), part = name.substring(split+1);
            int tool = List.of("sword","shovel","pickaxe","axe","hoe").indexOf(part);
            int tier = List.of("wooden","copper","stone","golden","iron","diamond","netherite").indexOf(material);
            if (tool >= 0 && tier >= 0) return 1048 + tier*5 + tool;
            int armor = List.of("helmet","chestplate","leggings","boots").indexOf(part);
            tier = List.of("leather","copper","chainmail","iron","diamond","golden","netherite").indexOf(material);
            if (armor >= 0 && tier >= 0) return 1091 + tier*4 + armor;
        }
        return switch (name) {
            case "stone" -> 1;
            case "cobblestone" -> 74;
            case "grass_block" -> 66;
            case "dirt" -> 67;
            case "oak_planks" -> 75;
            case "torch" -> 407;
            case "chest" -> 416;
            case "apple" -> 1030;
            case "bow" -> 1031;
            case "arrow" -> 1032;
            case "diamond" -> 1035;
            case "emerald" -> 1036;
            case "iron_ingot" -> 1041;
            case "gold_ingot" -> 1045;
            case "stick" -> 1083;
            case "golden_apple" -> 1123;
            case "enchanted_golden_apple" -> 1124;
            case "shield" -> 1471;
            case "crossbow" -> 1517;
            case "trident" -> 1509;
            case "mace" -> 1399;
            case "elytra" -> 997;
            case "filled_map" -> 1262;
            case "map" -> 1407;
            case "compass" -> 1175;
            case "clock" -> 1211;
            case "book" -> 1170;
            case "paper" -> 1169;
            case "blaze_rod" -> 1290;
            case "player_head" -> 1411;
            case "carved_pumpkin" -> 447;
            case "skeleton_skull" -> 1409;
            case "zombie_head" -> 1412;
            case "creeper_head" -> 1413;
            case "wither_skeleton_skull" -> 1410;
            case "dragon_head" -> 1414;
            case "totem_of_undying" -> 1479;
            case "fishing_rod" -> 1210;
            case "ender_pearl" -> 1289;
            case "nether_star" -> 1416;
            case "barrier" -> 594;
            case "item_frame" -> 1400;
            case "glow_item_frame" -> 1401;
            case "redstone" -> 847;
            case "diamond_block" -> 141;
            case "gold_block" -> 140;
            case "iron_block" -> 131;
            case "emerald_block" -> 531;
            default -> -1;
        };
    }

    public static byte[] equipment(int id, Map<Integer,ItemStack> slots) {
        if (slots.isEmpty()) throw new IllegalArgumentException("Empty equipment");
        Packets p = new Packets(105).v(id);
        int n = slots.size();
        for (var e : slots.entrySet()) {
            p.u(e.getKey() | (--n == 0 ? 0 : 128));
            p.item(e.getValue());
        }
        return p.done();
    }

    public static final class Meta {
        private final Packets p;
        public Meta(int id) { p = new Packets(102).v(id); }
        private Packets field(int i, int t) { return p.u(i).v(t); }
        public Meta bits(int i, int x) { field(i,0).u(x); return this; }
        public Meta integer(int i, int x) { return number(i,1,x); }
        public Meta number(int i, int type, int x) { field(i,type).v(x); return this; }
        public Meta longValue(int i, long x) {
            field(i,2);
            while ((x & ~127L) != 0) { p.u((int)x & 127 | 128); x >>>= 7; }
            p.u((int)x); return this;
        }
        public Meta decimal(int i, float x) { field(i,3).b.writeFloat(x); return this; }
        public Meta string(int i, String s) { field(i,4).str(s); return this; }
        public Meta component(int i, Component c) { field(i,5).text(c); return this; }
        public Meta optional(int i, Component c) { field(i,6).optional(c); return this; }
        public Meta item(int i, ItemStack s) { field(i,7).item(s); return this; }
        public Meta bool(int i, boolean x) { field(i,8).flag(x); return this; }
        private Meta floats(int i, int type, float... values) {
            ByteBuf b = field(i,type).b;
            for (float f : values) b.writeFloat(f);
            return this;
        }
        public Meta rotations(int i, float x, float y, float z) { return floats(i,9,x,y,z); }
        public Meta bed(int i, Location l) { field(i,11).flag(l != null); if (l != null) p.pos(l); return this; }
        public Meta direction(int i, int x) { return number(i,12,x); }
        public Meta uuid(int i, UUID x) { field(i,13).flag(x != null); if (x != null) p.uuid(x); return this; }
        public Meta block(int i, int state) { return number(i,14,state); }
        public Meta pose(int i, int pose) { return number(i,20,pose); }
        public Meta vector(int i, float x, float y, float z) { return floats(i,39,x,y,z); }
        public Meta quaternion(int i, float x, float y, float z, float w) { return floats(i,40,x,y,z,w); }
        public Meta profile(int i,UUID id,String name,Collection<Skin> properties,String skin,String cape,String elytra,String model) {
            field(i,41).profileData(id,name,properties,skin,cape,elytra,model);
            return this;
        }
        public byte[] build() {
            byte[] data = new byte[p.b.writerIndex()+1];
            p.b.getBytes(0,data,0,data.length-1);
            data[data.length-1] = -1;
            return data;
        }
    }

    private void profileData(UUID id,String name,Collection<Skin> properties,String skin,String cape,String elytra,String model) {
        if (properties.size() > 16 || name != null && name.length() > 16)
            throw new IllegalArgumentException("Profile exceeds wire limits");
        if (name != null && id != null) flag(true).uuid(id).str(name);
        else {
            flag(false).optionalString(name).flag(id != null);
            if (id != null) uuid(id);
        }
        properties(properties).optionalString(skin).optionalString(cape).optionalString(elytra).flag(model != null);
        if (model != null) flag("slim".equalsIgnoreCase(model));
    }
    private Packets optionalString(String value) {
        flag(value != null);
        return value == null ? this : str(value);
    }
    private Packets properties(Collection<Skin> values) {
        v(values.size());
        for (Skin s : values) str(s.name).str(s.value).optionalString(s.signature);
        return this;
    }
    public record Skin(String name, String value, String signature) {}
    public record Profile(UUID id, String name, Collection<Skin> properties, int mode, boolean listed,
                          int latency, Component display, int order, boolean hat) {}
    public static byte[] info(int mask, Collection<Profile> players) {
        Packets p = new Packets(72).u(mask).v(players.size());
        for (Profile a : players) {
            p.uuid(a.id);
            if ((mask & 1) != 0) p.str(a.name).properties(a.properties);
            if ((mask & 2) != 0) p.flag(false);
            if ((mask & 4) != 0) p.v(a.mode);
            if ((mask & 8) != 0) p.flag(a.listed);
            if ((mask & 16) != 0) p.v(a.latency);
            if ((mask & 32) != 0) p.optional(a.display);
            if ((mask & 64) != 0) p.v(a.order);
            if ((mask & 128) != 0) p.flag(a.hat);
        }
        return p.done();
    }
    public static byte[] forget(Collection<UUID> players) {
        Packets p = new Packets(71).v(players.size());
        players.forEach(p::uuid);
        return p.done();
    }
    public record Team(Component display, Component prefix, Component suffix, int visibility, int collision, int color, int options) {}
    public static byte[] team(String name, int method, Team t, Collection<String> members) {
        Packets p = new Packets(112).str(name).u(method);
        if (method == 0 || method == 2) {
            p.text(t.display).text(t.prefix).text(t.suffix).v(t.visibility).v(t.collision);
            boolean colored = t.color >= 0 && t.color < 16;
            p.flag(colored);
            if (colored) p.v(t.color);
            p.u(t.options);
        }
        if (method == 0 || method == 3 || method == 4) { p.v(members.size()); members.forEach(p::str); }
        return p.done();
    }
    public static byte[] objective(String name, int mode, Component display, int render) {
        Packets p = new Packets(109).str(name).u(mode);
        if (mode != 1) p.text(display).v(render).flag(false);
        return p.done();
    }
    public static byte[] display(int slot, String name) { return new Packets(101).v(slot).str(name).done(); }
    public static byte[] score(String owner, String name, int value, Component display) {
        return new Packets(113).str(owner).str(name).v(value).optional(display).flag(false).done();
    }
    public static byte[] resetScore(String owner, String name) {
        Packets p = new Packets(81).str(owner).flag(name != null);
        if (name != null) p.str(name);
        return p.done();
    }
    public static byte[] chat(Component text, boolean overlay) { return new Packets(125).text(text).flag(overlay).done(); }
    public static byte[] screen(int id, int menu, Component title) { return new Packets(61).v(id).v(menu).text(title).done(); }
    public static byte[] content(int id, int state, List<ItemStack> slots, ItemStack cursor) {
        Packets p = new Packets(19).v(id).v(state).v(slots.size());
        for (ItemStack item : slots) p.item(item);
        p.item(cursor);
        return p.done();
    }
    public static byte[] slot(int id, int state, int index, ItemStack item) {
        Packets p = new Packets(21).v(id).v(state);
        p.b.writeShort(index); p.item(item);
        return p.done();
    }
    public static byte[] cursor(ItemStack item) {
        Packets p = new Packets(99);
        p.item(item);
        return p.done();
    }

    // The bridge reports clicks but does not copy the resulting chest or cursor back to Bukkit.
    public static final class Menu {
        private final Player player;
        private final Inventory top;
        private final Plugin plugin;
        private ItemStack held;

        public Menu(Plugin plugin,Player player,Inventory top) {
            this.plugin = plugin;
            this.player = player;
            this.top = top;
        }
        private void hand(ItemStack item) {
            held = item == null || item.isEmpty() ? null : item.clone();
            player.setItemOnCursor(held);
            // The server first resynchronizes the cancelled click.
            org.bukkit.Bukkit.getScheduler().runTask(plugin,() -> {
                if (player.isOnline() && player.getOpenInventory().getTopInventory() == top) send(player,cursor(held));
            });
        }
        public void close() {
            if (held == null) return;
            ItemStack rest = held;
            held = null;
            player.setItemOnCursor(null);
            for (var item : player.getInventory().addItem(rest).values())
                player.getWorld().dropItemNaturally(player.getLocation(),item);
            send(player,cursor(null));
        }
        public void click(InventoryClickEvent e,BiPredicate<Integer,ItemStack> allowed) {
            if (e.isCancelled() || e.getView().getTopInventory()!=top || e.getWhoClicked()!=player) return;
            e.setCancelled(true);
            int raw = e.getRawSlot(), n = top.getSize();
            if (raw<0 || raw>=n+36) return;
            boolean upper = raw<n;
            Inventory inv = upper ? top : player.getInventory();
            int slot = upper ? raw : (raw-n+9)%36;
            ItemStack old = inv.getItem(slot);
            if (old!=null && old.isEmpty()) old=null;
            if (upper && !allowed.test(slot,null)) return;
            switch (e.getClick()) {
                case SHIFT_LEFT, SHIFT_RIGHT -> {
                    if (old==null) return;
                    Inventory target = upper ? player.getInventory() : top;
                    int limit = upper ? 36 : n;
                    for (int pass=0;pass<2 && old!=null;pass++) for (int i=0;i<limit;i++) {
                        if (!upper && !allowed.test(i,old)) continue;
                        ItemStack dest = target.getItem(i);
                        if (dest!=null && dest.isEmpty()) dest=null;
                        if ((dest==null)!=(pass==1) || dest!=null && !dest.isSimilar(old)) continue;
                        int amount = dest==null ? 0 : dest.getAmount();
                        int moved = Math.min(old.getAmount(),old.getMaxStackSize()-amount);
                        if (moved<=0) continue;
                        target.setItem(i,old.asQuantity(amount+moved));
                        old = moved==old.getAmount() ? null : old.asQuantity(old.getAmount()-moved);
                        if (old==null) break;
                    }
                    inv.setItem(slot,old);
                }
                case NUMBER_KEY -> {
                    int hot = e.getHotbarButton();
                    if (hot<0 || hot>8) return;
                    var other = player.getInventory().getItem(hot);
                    if (upper && !allowed.test(slot,other)) return;
                    inv.setItem(slot,other);
                    player.getInventory().setItem(hot,old);
                }
                case LEFT, RIGHT -> {
                    if (upper && !allowed.test(slot,held)) return;
                    boolean right = e.isRightClick();
                    if (held==null) {
                        if (old==null) return;
                        int take = right ? (old.getAmount()+1)/2 : old.getAmount();
                        inv.setItem(slot,take==old.getAmount() ? null : old.asQuantity(old.getAmount()-take));
                        hand(old.asQuantity(take));
                    } else if (old==null || old.isSimilar(held)) {
                        int count = old==null ? 0 : old.getAmount();
                        int moved = Math.min(right ? 1 : held.getAmount(),held.getMaxStackSize()-count);
                        if (moved<=0) return;
                        inv.setItem(slot,held.asQuantity(count+moved));
                        hand(moved==held.getAmount() ? null : held.asQuantity(held.getAmount()-moved));
                    } else {
                        inv.setItem(slot,held);
                        hand(old);
                    }
                }
                default -> {}
            }
        }
    }

    public static byte[] camera(int id) { return new Packets(96).v(id).done(); }
    public static byte[] block(Location l, int state) { return new Packets(9).pos(l).v(state).done(); }
    public static byte[] blockEntity(Location l, int type, byte[] networkNbt) {
        Packets p = new Packets(7).pos(l).v(type);
        if (networkNbt.length == 0) p.u(0); else p.b.writeBytes(networkNbt);
        return p.done();
    }
    public static byte[] sign(Location l, boolean front) { return new Packets(62).pos(l).flag(front).done(); }
    public record Icon(int type, int x, int z, int direction, Component name) {}
    public static byte[] map(int id, int scale, boolean locked, Collection<Icon> icons, int x, int z, int width, int height, byte[] colors) {
        Packets p = new Packets(53).v(id).u(scale).flag(locked).flag(icons != null);
        if (icons != null) {
            p.v(icons.size());
            for (Icon i : icons) p.v(i.type).u(i.x).u(i.z).u(i.direction).optional(i.name);
        }
        if (colors == null) return p.u(0).done();
        if (x < 0 || z < 0 || width < 1 || height < 1 || width > 128-x || height > 128-z || colors.length != width*height)
            throw new IllegalArgumentException("Invalid map patch");
        p.u(width).u(height).u(x).u(z).v(colors.length).b.writeBytes(colors);
        return p.done();
    }
    public static byte[] sound(String key, int category, Location l, float volume, float pitch, long seed) {
        Packets p = new Packets(120).v(0).str(key).flag(false).v(category);
        p.b.writeInt((int)(l.getX()*8)).writeInt((int)(l.getY()*8)).writeInt((int)(l.getZ()*8))
            .writeFloat(volume).writeFloat(pitch).writeLong(seed);
        return p.done();
    }
    public static byte[] gameEvent(int event, float value) {
        Packets p = new Packets(40).u(event); p.b.writeFloat(value); return p.done();
    }
    public static byte[] attributes(int id, Map<Integer,Double> values) {
        Packets p = new Packets(135).v(id).v(values.size());
        values.forEach((key,value) -> p.v(key).b.writeDouble(value).writeByte(0));
        return p.done();
    }
    public static byte[] event(int id, int event) {
        Packets p = new Packets(35); p.b.writeInt(id).writeByte(event); return p.done();
    }
}
