package de.oliver.fancynpcs.v26_4.attributes;

import de.oliver.fancynpcs.api.NpcAttribute;
import de.oliver.fancynpcs.v26_4.Npc_26_4;
import java.util.*;
import org.bukkit.DyeColor;
import org.bukkit.entity.*;

public final class Attributes_26_4 {
    private static List<EntityType> types(Class<?> base) {
        return Arrays.stream(EntityType.values()).filter(t -> t.getEntityClass() != null &&
            base.isAssignableFrom(t.getEntityClass())).toList();
    }
    private static NpcAttribute attribute(String name, List<EntityType> types, String... options) {
        return new NpcAttribute(name,options.length == 0 ? List.of("true","false") : List.of(options),
            types,(npc,value) -> ((Npc_26_4)npc).setAttribute(name,value));
    }
    public static List<NpcAttribute> getAllAttributes() {
        var result = new ArrayList<NpcAttribute>();
        var entities = types(Entity.class);
        for (String key : List.of("on_fire","invisible","silent","shaking","on_ground")) result.add(attribute(key,entities));
        result.add(attribute("pose",List.of(EntityType.PLAYER),"standing","crouching","sleeping","swimming","sitting"));
        result.add(attribute("show_arms",List.of(EntityType.ARMOR_STAND)));
        result.add(attribute("baby",types(Ageable.class)));
        result.add(attribute("use_item",types(LivingEntity.class),"main_hand","off_hand","none"));
        var colors = Arrays.stream(DyeColor.values()).map(Enum::name).toArray(String[]::new);
        result.add(attribute("dancing",List.of(EntityType.ALLAY,EntityType.PIGLIN)));
        result.add(attribute("playing_dead",List.of(EntityType.AXOLOTL)));
        result.add(attribute("charging",List.of(EntityType.VEX)));
        result.add(attribute("horns",List.of(EntityType.GOAT),"both","left","right","none"));
        result.add(attribute("wool_color",List.of(EntityType.SHEEP),colors));
        result.add(attribute("sheared",List.of(EntityType.SHEEP)));
        result.add(attribute("color",List.of(EntityType.SHULKER),colors));
        result.add(attribute("shield",List.of(EntityType.SHULKER),"open","closed"));
        result.add(attribute("collar_color",List.of(EntityType.CAT,EntityType.WOLF),colors));
        result.add(attribute("pose",List.of(EntityType.CAT,EntityType.FOX),"standing","sitting","sleeping"));
        result.add(attribute("pose",List.of(EntityType.WOLF,EntityType.PARROT),"standing","sitting"));
        result.add(attribute("pose",List.of(EntityType.HORSE),"standing","eating","rearing"));
        result.add(attribute("pose",List.of(EntityType.PANDA),"standing","sitting","onBack","rolling"));
        result.add(attribute("pose",List.of(EntityType.ARMADILLO),"idle","rolling","scared","unrolling"));
        result.add(attribute("type",List.of(EntityType.FOX),"red","snow"));
        result.add(attribute("type",List.of(EntityType.MOOSHROOM),"red","brown"));
        result.add(attribute("variant",List.of(EntityType.HORSE),"white","creamy","chestnut","brown","black","gray","dark_brown"));
        result.add(attribute("markings",List.of(EntityType.HORSE),"none","white","white_field","white_dots","black_dots"));
        result.add(attribute("variant",List.of(EntityType.AXOLOTL),"lucy","wild","gold","cyan","blue"));
        result.add(attribute("variant",List.of(EntityType.PARROT),"red_blue","blue","green","yellow_blue","gray"));
        result.add(attribute("variant",List.of(EntityType.RABBIT),"brown","white","black","white_splotched","gold","salt","evil"));
        result.add(attribute("gene",List.of(EntityType.PANDA),"normal","lazy","worried","playful","brown","weak","aggressive"));
        result.add(attribute("eating",List.of(EntityType.PANDA)));
        result.add(attribute("angry",List.of(EntityType.WOLF,EntityType.BEE)));
        for (String key : List.of("sting","nectar","rolling")) result.add(attribute(key,List.of(EntityType.BEE)));
        result.add(attribute("billboard",types(Display.class),"fixed","vertical","horizontal","center"));
        free(result,EntityType.TEXT_DISPLAY,"text");
        free(result,EntityType.BLOCK_DISPLAY,"block");
        free(result,EntityType.INTERACTION,"width","height");
        free(result,EntityType.SLIME,"size");
        return result;
    }
    private static void free(List<NpcAttribute> result,EntityType type,String... keys) {
        for (String k : keys) result.add(new NpcAttribute(k,List.of(),List.of(type),
            (npc,value) -> ((Npc_26_4)npc).setAttribute(k,value)));
    }
}
