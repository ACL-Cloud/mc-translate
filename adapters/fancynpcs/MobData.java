package de.oliver.fancynpcs.v26_4;

import com.fancyinnovations.fancynpcs.libs.chatcolorhandler.paper.PaperColor;
import java.util.*;
import nativehost.Blocks;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

final class MobData {
    private static int index(String name,String... keys) {
        return name == null ? 0 : Math.max(0,Arrays.asList(keys).indexOf(name));
    }
    private static int color(String name,int fallback) {
        if (name != null) for (var c : DyeColor.values()) if (c.name().equalsIgnoreCase(name)) return c.getWoolData();
        return fallback;
    }
    private static float size(String s) {
        try {
            float n = Float.parseFloat(s);
            return Float.isFinite(n) ? Math.clamp(n,0f,127f) : 1;
        } catch (NumberFormatException e) { return 1; }
    }
    static void write(Packets.Meta m,EntityType type,Map<String,String> values,Player viewer) {
        String pose = values.getOrDefault("pose","standing"), variant = values.get("variant");
        boolean sitting = pose.equals("sitting"), sleeping = pose.equals("sleeping");
        boolean angry = Boolean.parseBoolean(values.get("angry"));
        switch (type) {
            case ALLAY -> m.bool(16,Boolean.parseBoolean(values.get("dancing")));
            case PIGLIN -> m.bool(19,Boolean.parseBoolean(values.get("dancing")));
            case ARMADILLO -> m.number(18,36,index(pose,"idle","rolling","scared","unrolling"));
            case AXOLOTL -> m.integer(18,index(variant,"lucy","wild","gold","cyan","blue"))
                .bool(19,Boolean.parseBoolean(values.get("playing_dead")));
            case BEE -> m.bits(18,(Boolean.parseBoolean(values.get("rolling"))?2:0)
                | (Boolean.parseBoolean(values.get("sting"))?4:0) | (Boolean.parseBoolean(values.get("nectar"))?8:0))
                .longValue(19,angry ? Long.MAX_VALUE : 0);
            case SHEEP -> m.bits(18,color(values.get("wool_color"),0) | (Boolean.parseBoolean(values.get("sheared"))?16:0));
            case FOX -> m.integer(18,"snow".equals(values.get("type"))?1:0).bits(19,sitting?1:sleeping?32:0);
            case MOOSHROOM -> m.integer(18,"brown".equals(values.get("type"))?1:0);
            case GOAT -> {
                String horns = values.getOrDefault("horns","both");
                m.bool(19,horns.equals("both") || horns.equals("left")).bool(20,horns.equals("both") || horns.equals("right"));
            }
            case SHULKER -> m.bits(17,"open".equals(values.get("shield"))?100:0).bits(18,color(values.get("color"),16));
            case VEX -> m.bits(16,Boolean.parseBoolean(values.get("charging"))?1:0);
            case SLIME -> m.integer(18,Math.max(1,(int)size(values.getOrDefault("size","1"))));
            case INTERACTION -> m.decimal(8,size(values.getOrDefault("width","1"))).decimal(9,size(values.getOrDefault("height","1")));
            case RABBIT -> m.integer(18,"evil".equals(variant) ? 99 : index(variant,"brown","white","black","white_splotched","gold","salt"));
            case HORSE -> m.bits(18,pose.equals("rearing")?32:pose.equals("eating")?16:0)
                .integer(19,index(variant,"white","creamy","chestnut","brown","black","gray","dark_brown")
                    | index(values.get("markings"),"none","white","white_field","white_dots","black_dots")<<8);
            case PARROT -> m.bits(18,sitting?1:0).integer(20,index(variant,"red_blue","blue","green","yellow_blue","gray"));
            case CAT, WOLF -> {
                m.bits(18,(sitting?1:0) | (values.containsKey("collar_color")?4:0));
                if (type == EntityType.CAT) m.bool(21,sleeping).integer(23,color(values.get("collar_color"),14));
                else m.integer(21,color(values.get("collar_color"),14)).longValue(22,angry?Long.MAX_VALUE:0);
            }
            case PANDA -> {
                int gene = index(values.get("gene"),"normal","lazy","worried","playful","brown","weak","aggressive");
                m.integer(20,Boolean.parseBoolean(values.get("eating"))?1:0).bits(21,gene).bits(22,gene)
                    .bits(23,sitting?8:pose.equals("onback")?16:pose.equals("rolling")?4:0);
            }
            case TEXT_DISPLAY, ITEM_DISPLAY, BLOCK_DISPLAY -> {
                m.bits(15,index(values.get("billboard"),"fixed","vertical","horizontal","center"));
                if (type == EntityType.TEXT_DISPLAY) m.component(23,(Component)PaperColor.handler().translate(values.getOrDefault("text",""),viewer));
                if (type == EntityType.BLOCK_DISPLAY) {
                    var block = Material.matchMaterial(values.getOrDefault("block","stone"));
                    if (block != null && block.isBlock()) m.block(23,Blocks.id(block.createBlockData().getAsString()));
                }
            }
            default -> {}
        }
    }
}
