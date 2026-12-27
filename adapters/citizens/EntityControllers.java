package net.citizensnpcs.npc;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.entity.EntityType;

public class EntityControllers {
    private static final Map<EntityType, Supplier<? extends EntityController>> TYPES = new EnumMap<>(EntityType.class);

    public static void put(EntityType type, Supplier<? extends EntityController> controller) { TYPES.put(type, controller); }
    public static boolean controllerExistsForType(EntityType type) { return TYPES.containsKey(type); }
    public static EntityController createForType(EntityType type) {
        var controller = TYPES.get(type);
        if (controller == null) throw new IllegalArgumentException("Unknown EntityType: " + type);
        return controller.get();
    }
    public static void setEntityControllerForType(EntityType type, Class<? extends EntityController> controller) {
        put(type, () -> {
            try { return controller.getConstructor().newInstance(); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        });
    }
}
