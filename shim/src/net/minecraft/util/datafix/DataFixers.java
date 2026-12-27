package net.minecraft.util.datafix;

import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import net.minecraft.nbt.*;
import net.minecraft.util.datafix.fixes.References;

public final class DataFixers {
    public static DataFixer getDataFixer() {
        return (type, input, from, to) -> {
            if (type != References.ITEM_STACK || from >= to) return input;
            var root = ((CompoundTag) input.getValue()).copy();
            if (root.contains("Count")) {
                root.putInt("count", root.getInt("Count"));
                root.remove("Count");
            }
            var legacy = root.getCompound("tag");
            if (legacy != null) {
                var components = new CompoundTag();
                var display = legacy.getCompound("display");
                if (display != null && display.contains("Name")) {
                    components.putString("minecraft:custom_name", display.getString("Name"));
                    display.remove("Name");
                    if (display.keySet().isEmpty()) legacy.remove("display");
                }
                for (String key : new String[]{"ench", "Enchantments"}) {
                    ListTag list = legacy.getList(key);
                    if (list == null) continue;
                    var levels = new CompoundTag();
                    for (int i = 0; i < list.size(); i++) {
                        var e = list.getCompound(i);
                        String name = e.getInt("id") == 34 ? "unbreaking" : e.getString("id");
                        if (!name.isEmpty()) levels.putInt(name.contains(":") ? name : "minecraft:" + name, e.getInt("lvl"));
                    }
                    components.put("minecraft:enchantments", levels);
                    if (levels.keySet().size() == list.size()) legacy.remove(key);
                }
                if (!legacy.keySet().isEmpty()) components.put("minecraft:custom_data", legacy);
                root.remove("tag");
                if (root.getCompound("components") != null) components.merge(root.getCompound("components"));
                root.put("components", components);
            }
            return new Dynamic<>(NbtOps.INSTANCE, root);
        };
    }
}
