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
import org.bukkit.SoundCategory;
import io.papermc.paper.scoreboard.numbers.NumberFormat;

/** Play payloads for protocol 779, before framing and compression. */
public final class Packets {
    private static final AtomicInteger NEXT = new AtomicInteger(Integer.MAX_VALUE / 2);
    public static int peekId() { return NEXT.get(); }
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

    /** What a message on its way to a player holds, to read; null when it is something else. */
    public static ByteBuf payload(Object message) {
        return message instanceof Net.Raw r ? Unpooled.wrappedBuffer(r.bytes()) : message instanceof ByteBuf b ? b.duplicate() : null;
    }
    public static Object message(byte[] packet) { return new Net.Raw(packet); }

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
    /** Another title for the menu a player looks at. */
    public static void title(Player player, Component title) { ((NPlayer) player).title(title); }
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

    private final ByteBuf b;
    private Packets(ByteBuf buffer) { b = buffer; }
    private Packets(int id) { this(Unpooled.buffer()); v(id); }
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
        new Packets(out).motion(speed);
    }
    public static void writeText(ByteBuf out, Component value) {
        new Packets(out).text(value);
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
    public static void writeItemCost(ByteBuf out,ItemStack stack) {
        ByteBuf encoded = Unpooled.buffer();
        try {
            writeItem(encoded,stack);
            int count = readInt(encoded);
            if (count<=0) throw new IllegalArgumentException("Empty merchant cost");
            int type = readInt(encoded), added = readInt(encoded), removed = readInt(encoded);
            if (removed!=0) throw new IllegalArgumentException("Removed components in merchant cost");
            new Packets(out).v(type).v(count).v(added);
            out.writeBytes(encoded);
        } finally { encoded.release(); }
    }
    public static void writeItem(ByteBuf out,ItemStack stack) { new Packets(out).item(stack); }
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
                        extras(meta,profile,model,custom);
                        b.writeBytes(base);
                    } finally { base.release(); }
                }
                return;
            }
            catch (IllegalStateException ex) {
                if (!ex.getMessage().contains("operation item.write is not supported")) throw ex;
                bridgeItems = false;
            }
        }
        int type = itemId(stack);
        if (type <= 0) { v(0); return; }
        if (meta == null) { v(stack.getAmount()).v(type).v(0).v(0); return; }
        int damage = meta instanceof org.bukkit.inventory.meta.Damageable dm ? dm.getDamage() : 0;
        var lore = meta.lore();
        Map<Integer,Integer> enchants = new TreeMap<>();
        meta.getEnchants().forEach((key,level) -> {
            int id = ENCHANTMENTS.indexOf(key.getKey().getKey());
            if (id>=0) enchants.put(id,level);
        });
        int count = (enchants.isEmpty() ? 0 : 1) + (map ? 1 : 0) + (damage > 0 ? 1 : 0) + (meta.hasDisplayName() ? 1 : 0)
            + (lore != null ? 1 : 0) + (meta.hasEnchantmentGlintOverride() ? 1 : 0);
        v(stack.getAmount()).v(type).v(count+extra).v(0);
        extras(meta,profile,model,custom);
        if (damage > 0) v(3).v(damage);
        if (meta.hasDisplayName()) v(6).text(meta.displayName());
        if (lore != null) { v(11).v(lore.size()); lore.forEach(this::text); }
        if (meta.hasEnchantmentGlintOverride())
            v(21).flag(meta.getEnchantmentGlintOverride());
        if (!enchants.isEmpty()) {
            v(13).v(enchants.size());
            enchants.forEach((key,level) -> v(key).v(level));
        }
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
    // Protocol 779 item IDs in lexicographic Bukkit key order. The API has no numeric wire IDs.
    private static final class ItemIds {
        static final int[] ORDER = {
            1277,1006,885,1007,916,437,959,1142,231,179,79,902,93,389,1129,357,536,938,219,971,0,1337,316,129,
            1596,1039,123,6,838,821,558,1626,570,1030,1627,1026,1315,1430,1628,1032,1163,1325,254,239,317,1405,352,189,
            891,1019,922,443,965,1148,88,364,543,85,908,1018,390,1135,363,542,944,1532,594,452,1316,547,99,1557,
            1317,1284,1558,1463,1464,1465,1540,350,1002,883,1003,914,435,957,1140,229,177,77,900,91,391,1127,355,534,
            936,217,1457,1258,1193,1592,612,726,774,758,742,1209,1238,710,988,694,642,658,593,277,309,293,1563,1564,
            1565,563,1629,1534,1298,1290,1379,1453,1254,1189,1588,608,722,770,754,738,1205,1234,1173,706,984,808,315,690,
            638,654,589,273,305,289,1347,1625,1240,676,1239,1170,402,1529,1031,1029,789,784,799,1090,1398,1364,1630,1300,
            1166,373,509,550,388,809,1454,1255,1190,1589,609,723,771,755,739,1206,1235,1174,707,985,329,477,691,639,
            655,590,274,306,290,1606,790,785,800,1151,130,1177,1274,1275,1273,1265,1631,252,429,430,1242,11,12,13,
            14,15,873,1348,1308,1553,1576,1403,994,1535,447,1312,1301,1362,671,1102,1100,1099,1101,1034,1008,886,1009,917,
            438,960,1143,232,180,80,903,94,392,1130,358,537,939,220,416,990,1286,1304,571,403,64,143,475,516,
            619,1570,573,667,508,247,523,468,51,28,37,410,1459,409,52,61,62,63,60,53,54,55,431,1167,
            1211,313,1033,124,105,68,1610,9,842,825,566,74,372,421,548,249,1222,1214,1161,1326,546,1439,851,1175,
            1531,810,1285,1287,1218,1441,1121,1426,1219,1260,1056,481,132,1098,1657,490,1665,1096,925,1341,1673,1649,1095,1057,
            1431,1043,1543,1097,1515,1482,109,1055,1054,1474,1053,456,947,323,1305,472,474,515,1574,467,1261,417,415,1365,
            1521,1413,1366,892,923,444,966,332,1149,225,72,86,909,334,393,1136,365,544,187,945,1517,1562,151,167,
            159,668,379,248,370,1451,1252,1187,1586,606,720,768,752,736,1203,1232,704,982,688,636,652,587,271,303,
            287,572,310,1632,1010,887,1011,918,439,961,1144,233,182,81,904,95,394,1131,359,538,940,222,661,383,
            664,871,793,779,804,794,780,805,256,795,781,806,796,782,807,797,778,803,1484,404,8,844,827,568,
            471,106,110,120,116,112,108,118,114,845,828,569,473,1276,1268,969,1035,1076,141,1110,1108,1107,1077,1434,
            1109,1513,119,1075,1074,1477,1073,4,841,824,562,67,620,1508,858,1327,1309,1466,528,1414,777,1281,1168,65,
            859,1349,1609,1605,1172,1367,997,1036,531,115,1420,1124,524,1458,525,408,526,834,816,561,527,530,1389,1302,
            1289,1390,1391,1374,1393,1633,144,133,482,1658,491,1666,926,1674,1650,1544,948,152,168,160,864,1613,418,1086,
            1297,251,1528,1262,1394,791,786,801,257,1418,1419,1210,1536,1119,1028,1624,1526,1634,1520,1402,255,240,1318,1635,
            1328,1604,1350,419,991,1380,1291,1566,243,1294,498,1303,1524,1552,1221,1401,501,1329,457,1213,1530,1319,140,1045,
            1292,111,1123,1066,1114,1408,1112,311,1111,1067,1433,1113,1512,1065,1064,1476,1063,2,837,820,554,66,104,1449,
            1250,1185,1584,604,718,766,750,734,1201,1230,702,980,686,634,650,585,269,301,285,1455,1256,1191,1590,610,
            724,772,756,740,1207,1236,708,986,692,640,656,591,275,307,291,1537,1368,1087,1527,1636,349,1381,596,1516,
            1637,1638,128,897,1382,855,1559,1556,1560,857,993,792,787,802,1310,1623,1639,1351,423,1156,1597,1598,463,459,
            462,464,461,458,460,1220,1071,480,131,1106,489,1104,911,1342,1103,1072,1432,1041,1105,1511,1481,107,1070,1069,
            1475,1068,933,1400,448,1021,432,1004,884,1005,915,436,958,1141,230,178,78,901,1266,92,395,1128,356,535,
            937,218,340,1483,420,1541,245,1037,117,1595,626,1153,1437,343,1157,1094,1092,1091,1436,1093,860,862,595,1445,
            1246,1181,1580,600,714,762,746,730,1197,1226,698,976,682,630,646,581,265,297,281,1450,1251,1186,1585,605,
            719,767,751,735,1202,1231,703,981,687,635,651,586,270,302,286,896,863,622,324,513,1447,1248,1183,1582,
            602,716,764,748,732,1199,1228,700,978,684,632,648,583,267,299,283,1470,1320,1561,1519,1399,1444,1245,1180,
            1579,599,713,761,745,729,1196,1225,697,975,681,629,645,580,264,296,280,672,1299,1383,1014,889,1015,920,
            441,963,1146,235,183,83,906,97,185,396,1133,361,540,942,223,1407,1594,499,1283,1280,1158,989,1640,1523,
            1338,345,344,405,833,815,549,831,813,553,466,1641,71,375,511,556,470,186,1311,479,1084,1500,1485,1504,
            1487,1488,1486,1489,1490,1491,1492,1493,1494,1495,1496,1502,1505,1506,1503,1497,1498,1507,1501,1499,1440,512,1438,1510,
            1330,1421,517,376,518,557,514,121,122,336,1416,1293,673,1081,142,1118,1116,1115,1082,1435,1046,1117,1514,1080,
            1047,1079,1478,1078,1607,449,878,998,881,999,912,433,955,1138,227,175,75,898,89,398,1125,353,532,934,
            215,856,406,1263,1321,1601,1685,1683,312,1443,1244,1179,1578,598,712,760,744,728,1195,1224,696,974,237,680,
            628,644,579,319,263,295,279,322,146,135,484,1660,493,1668,928,1676,1652,1546,950,154,170,162,866,614,
            616,617,618,615,469,1122,347,348,346,1012,888,1013,919,440,962,1145,234,181,82,905,96,399,1132,360,
            539,941,221,1322,1169,1352,1313,1603,624,371,996,1369,1306,1525,1385,1415,1384,1375,1448,1249,1184,1583,603,717,
            765,749,733,1200,1229,701,979,341,685,633,649,584,321,268,300,284,852,327,1462,1269,1411,1642,69,1599,
            1406,1323,7,840,823,453,1567,1572,1573,565,1571,880,895,1568,1569,564,16,21,22,23,20,17,18,19,
            56,57,58,59,10,843,826,567,5,832,814,3,829,811,43,44,45,46,29,30,31,32,1016,890,
            1017,921,442,964,1147,184,84,907,98,397,1134,362,541,943,224,1460,314,1120,1404,39,1295,1154,968,659,
            382,663,660,1424,1423,381,662,551,1643,1217,1159,1331,446,1417,1282,1452,1253,1188,1587,607,721,769,753,737,
            1204,1233,705,983,689,637,653,588,272,304,288,411,412,380,413,1038,574,575,576,377,577,1425,1428,1429,
            1324,1427,970,1622,1376,1042,126,1044,127,1040,125,1176,1456,1257,1192,1591,611,725,773,757,741,1208,1237,709,
            987,330,478,839,822,559,675,236,103,666,378,669,552,253,693,641,657,592,318,276,308,292,847,849,
            877,113,848,476,850,670,503,1422,506,505,507,504,502,1575,1617,70,623,1288,972,1215,1160,1332,100,246,
            369,529,560,1270,846,1644,519,521,872,522,520,665,261,260,1608,1620,1645,1279,1307,331,1646,1471,258,250,
            1555,678,1480,1392,1621,1370,1354,1409,1353,1522,1647,1171,854,1371,1593,351,1538,1533,454,384,836,819,385,830,
            812,386,835,818,387,368,776,1339,1648,1616,422,424,427,426,428,425,1343,1155,1271,1554,1542,450,451,455,
            414,1468,1296,1363,1618,1467,241,328,1000,882,1001,913,434,956,1139,228,176,76,899,90,400,1126,354,533,
            935,216,1212,1333,1083,853,1,1061,374,510,555,465,879,1062,1060,894,1059,367,1473,817,1058,1539,1259,1355,
            1386,1085,194,206,214,192,204,195,207,212,200,196,208,193,205,198,210,190,202,197,209,199,211,191,
            203,213,201,1020,677,1241,339,38,48,49,50,47,1164,1340,40,1600,41,42,621,102,101,1518,1267,1551,
            1165,1334,1272,259,625,861,613,1022,1023,1615,244,1469,876,992,407,326,1461,1479,1344,875,1682,1681,1509,874,
            1216,1162,1335,788,783,798,24,34,35,36,33,25,26,27,775,1024,1025,1336,338,1684,1602,1614,1378,1345,
            1377,500,1346,1612,1372,1278,893,924,445,967,333,995,1150,226,73,87,910,335,401,1137,366,545,188,946,
            674,1152,147,485,136,1661,494,1669,929,1677,1653,1547,951,155,171,163,148,137,486,1662,495,1670,930,1678,
            1654,1548,952,156,172,164,868,867,150,139,488,1664,497,1672,932,1680,1656,1550,954,158,174,166,870,149,
            138,487,1663,496,1671,931,1679,1655,1549,953,157,173,165,869,1619,145,134,483,1659,492,1667,927,1675,1651,
            1545,949,153,169,161,865,337,242,1089,1088,1442,1243,1178,1577,597,711,759,743,727,1194,1223,695,973,679,
            627,643,578,320,262,294,278,1611,342,1395,1373,325,1410,1357,1356,1027,1314,1051,1052,1050,1049,1472,1048,1264,
            1396,1397,1446,1247,1182,1581,601,715,763,747,731,1198,1227,699,977,238,683,631,647,582,266,298,282,1387,
            1412,1359,1360,1358,1361,1388,
        };
        static final Map<String,Integer> IDS = new HashMap<>();
        static final String[] NAMES = new String[ORDER.length];
        static {
            var keys = org.bukkit.Registry.ITEM.stream().map(t -> t.getKey()).filter(k -> k.getNamespace().equals("minecraft"))
                .map(k -> k.getKey()).sorted().toList();
            if (keys.size()!=ORDER.length) throw new IllegalStateException("Item registry differs from protocol 779");
            for (int i=0;i<ORDER.length;i++) {
                IDS.put(keys.get(i),ORDER[i]);
                NAMES[ORDER[i]] = keys.get(i);
            }
        }
    }
    public static int itemId(ItemStack s) { return s==null ? 0 : ItemIds.IDS.getOrDefault(s.getType().getKey().getKey(),0); }
    public static String itemName(int id) { return ItemIds.NAMES[id]; }
    public static final List<String> ENCHANTMENTS = List.of("""
            aqua_affinity bane_of_arthropods binding_curse blast_protection breach channeling density depth_strider
            efficiency feather_falling fire_aspect fire_protection flame fortune frost_walker impaling
            infinity knockback looting loyalty luck_of_the_sea lunge lure mending
            multishot piercing power projectile_protection protection punch quick_charge respiration
            riptide sharpness silk_touch smite soul_speed sweeping_edge swift_sneak thorns
            unbreaking vanishing_curse wind_burst
            """.trim().split("\\s+"));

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

    /** Metadata already encoded by a packet plugin, including its end marker. */
    public static byte[] metadata(int id, ByteBuf fields) {
        Packets packet = new Packets(102).v(id);
        packet.b.writeBytes(fields, fields.readerIndex(), fields.readableBytes());
        return packet.done();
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
    public static byte[] objective(String name, int mode, Component display, int render) { return objective(name, mode, display, render, null); }
    public static byte[] objective(String name, int mode, Component display, int render, NumberFormat format) {
        Packets p = new Packets(109).str(name).u(mode);
        if (mode != 1) p.text(display).v(render).format(format);
        return p.done();
    }
    private Packets format(NumberFormat f) {
        flag(f != null);
        if (f == null) return this;
        if (f instanceof io.papermc.paper.scoreboard.numbers.FixedFormat x) return v(2).text(x.component());
        if (!(f instanceof io.papermc.paper.scoreboard.numbers.StyledFormat x)) return v(0);
        JsonObject style = JsonParser.parseString(Convert.json(Component.text("x", x.style()).append(Component.empty()))).getAsJsonObject();
        style.remove("text"); style.remove("extra");
        return v(1).tagValue(style);
    }
    public static byte[] display(int slot, String name) { return new Packets(101).v(slot).str(name).done(); }
    public static byte[] score(String owner, String name, int value, Component display) { return score(owner, name, value, display, null); }
    public static byte[] score(String owner, String name, int value, Component display, NumberFormat format) {
        return new Packets(113).str(owner).str(name).v(value).optional(display).format(format).done();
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
                    for (int pass=0;pass<2 && old!=null;pass++) for (int k=0;k<limit;k++) {
                        int i = upper ? (44-k)%36 : k; // from the last slot shown, like the game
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
    public static byte[] signText(Location l,Component[] lines) { return signText(l,lines,null,false); }
    public static byte[] signText(Location l,Component[] lines,org.bukkit.DyeColor color,boolean glowing) {
        JsonArray messages = new JsonArray();
        for (int i=0;i<4;i++) {
            Component line = i<lines.length ? lines[i] : null;
            messages.add(JsonParser.parseString(Convert.json(line==null ? Component.empty() : line)));
        }
        JsonObject face = new JsonObject(), root = new JsonObject();
        face.add("messages",messages);
        if (color != null) face.addProperty("color",color.name().toLowerCase(Locale.ROOT));
        face.addProperty("has_glowing_text",glowing);
        root.add("front_text",face);
        return new Packets(7).pos(l).v(7).tagValue(root).done();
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

    // What is shown to one player only.
    public static byte[] bar(UUID id, int action, net.kyori.adventure.bossbar.BossBar bar) {
        Packets p = new Packets(10).uuid(id).v(action);
        if (action == 0 || action == 3) p.text(bar.name());
        if (action == 0 || action == 2) p.b.writeFloat(bar.progress());
        if (action == 0 || action == 4) p.v(bar.color().ordinal()).v(bar.overlay().ordinal());
        if (action == 0 || action == 5) {
            int flags = 0;
            for (var f : bar.flags()) flags |= switch (f) { case DARKEN_SCREEN -> 1; case PLAY_BOSS_MUSIC -> 2; case CREATE_WORLD_FOG -> 4; };
            p.u(flags);
        }
        return p.done();
    }
    public static byte[] effect(int event, Location l, int data, boolean global) {
        Packets p = new Packets(48); p.b.writeInt(event); p.pos(l).b.writeInt(data); return p.flag(global).done();
    }
    public static byte[] cracks(int breaker, Location l, int stage) { return new Packets(6).v(breaker).pos(l).u(stage).done(); }
    public static byte[] hurt(int id, float yaw) { Packets p = new Packets(44).v(id); p.b.writeFloat(yaw); return p.done(); }
    public static byte[] health(float health, int food, float saturation) {
        Packets p = new Packets(107); p.b.writeFloat(health); p.v(food).b.writeFloat(saturation); return p.done();
    }
    public static byte[] silence(String sound, SoundCategory category) {
        Packets p = new Packets(122).u((category == null ? 0 : 1) | (sound == null ? 0 : 2));
        if (category != null) p.v(category.ordinal());
        return (sound == null ? p : p.str(sound)).done();
    }
    public static byte[] book(boolean off) { return new Packets(60).v(off ? 1 : 0).done(); }
    public static byte[] compass(Location l) {
        Packets p = new Packets(100).str(l.getWorld().getKey().toString()).pos(l); p.b.writeFloat(l.getYaw()).writeFloat(l.getPitch()); return p.done();
    }
    public static byte[] border(double x, double z, double from, double to, long ticks, double limit, int distance, int time) {
        Packets p = new Packets(45); p.b.writeDouble(x).writeDouble(z).writeDouble(from).writeDouble(to);
        long n = ticks;
        while ((n & ~127L) != 0) { p.u((int) (n & 127 | 128)); n >>>= 7; }
        return p.u((int) n).v((int) limit).v(distance).v(time).done();
    }
    public static byte[] cookie(String key, byte[] value) { Packets p = new Packets(123).str(key).v(value.length); p.b.writeBytes(value); return p.done(); }
    public static byte[] addEffect(int id, int effect, int amplifier, int duration, int flags) { return new Packets(136).v(id).v(effect).v(amplifier).v(duration).u(flags).done(); }
    public static byte[] removeEffect(int id, int effect) { return new Packets(80).v(id).v(effect).done(); }
    public static byte[] experience(float progress, int level, int total) { Packets p = new Packets(106); p.b.writeFloat(progress); return p.v(level).v(total).done(); }
    public static byte[] win() { return gameEvent(4, 1); }
}
