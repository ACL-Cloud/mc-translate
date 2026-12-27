package com.comphenix.protocol.reflect.instances;

import java.util.UUID;

public class MinecraftGenerator {
    public static final UUID SYS_UUID = new UUID(0,0);
    public static final Object AIR_ITEM_STACK = net.minecraft.world.item.ItemStack.EMPTY;
    public static final InstanceProvider INSTANCE = type -> {
        if (type == UUID.class) return SYS_UUID;
        if (type == net.minecraft.world.item.ItemStack.class) return AIR_ITEM_STACK;
        return type != null && type.isEnum() && type.getEnumConstants().length > 0 ? type.getEnumConstants()[0] : null;
    };
}
