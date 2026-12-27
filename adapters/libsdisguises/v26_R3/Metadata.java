package me.libraryaddict.disguise.utilities.reflection.v26_R3;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.util.*;
import me.libraryaddict.disguise.disguisetypes.DisguiseType;
import me.libraryaddict.disguise.disguisetypes.MetaIndex;
import nativehost.Packets;
import org.bukkit.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import static me.libraryaddict.disguise.disguisetypes.MetaIndex.*;

final class Metadata {
    // PacketEvents is a separate plugin, absent from the per-jar compiler classpath.
    private static final Method WRAP, WRITE, FIELD;
    static {
        try {
            Class<?> wrapper = Class.forName("com.github.retrooper.packetevents.wrapper.PacketWrapper");
            WRAP = wrapper.getMethod("createUniversalPacketWrapper", Object.class);
            WRITE = wrapper.getMethod("writeEntityMetadata", List.class);
            FIELD = Class.forName("me.libraryaddict.disguise.utilities.reflection.ReflectionManager")
                .getMethod("getEntityData", MetaIndex.class, Object.class, boolean.class);
            // LibsDisguises compares exact classes. PacketEvents returns Bukkit copies (ItemStackMock).
            for (MetaIndex<?> index : MetaIndex.values()) {
                if (index.getDefault() instanceof ItemStack item) {
                    var copy = new MetaIndex<>(index.getFlagWatcher(), index.getIndex(), item.clone());
                    if (!MetaIndex.setMetaIndex(MetaIndex.getName(index), copy)) throw new IllegalStateException("Item metadata");
                }
            }
            MetaIndex.setValues();
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static ByteBuf encode(Entity entity) {
        var watcher = DisguiseType.getType(entity.getType()).getWatcherClass();
        if (watcher == null) return Unpooled.buffer(1).writeByte(255);
        byte flags = flags(entity);
        var fields = new ArrayList<>();
        ByteBuf buffer = Unpooled.buffer();
        try {
            for (MetaIndex<?> index : MetaIndex.getMetaIndexes(watcher)) {
                fields.add(FIELD.invoke(null, index, value(entity, index, flags), true));
            }
            WRITE.invoke(WRAP.invoke(null, buffer), fields);
            return buffer;
        } catch (ReflectiveOperationException | RuntimeException e) {
            buffer.release();
            throw new IllegalStateException("Cannot encode metadata for " + entity.getType(), e);
        }
    }

    private static byte flags(Entity e) {
        int flags = (e.getFireTicks() > 0 ? 1 : 0) | (e.isSneaking() ? 2 : 0)
            | (e.isInvisible() ? 32 : 0) | (e.isGlowing() ? 64 : 0);
        if (e instanceof Player p && p.isSprinting()) flags |= 8;
        if (e instanceof LivingEntity l) flags |= (l.isSwimming() ? 16 : 0) | (l.isGliding() ? 128 : 0);
        return (byte) flags;
    }

    private static Object value(Entity e, MetaIndex<?> field, byte flags) {
        if (field == LIVING_HEALTH)
            return e instanceof LivingEntity living ? (float) living.getHealth() : (float) Body.of(e.getType()).health();
        if (field == ENTITY_META) return flags;
        if (field.getDefault() instanceof Enum<?> pose && pose.getDeclaringClass().getSimpleName().equals("EntityPose")) {
            String name = e.getPose().name();
            if ((flags & 128) != 0) name = "FALL_FLYING";
            else if ((flags & 16) != 0) name = "SWIMMING";
            else if ((flags & 2) != 0) name = "CROUCHING";
            for (var candidate : pose.getDeclaringClass().getEnumConstants())
                if (candidate.name().equals(name)) return candidate;
        }
        if (field == ENTITY_CUSTOM_NAME) return Optional.ofNullable(e.customName());
        if (field == ENTITY_CUSTOM_NAME_VISIBLE) return e.isCustomNameVisible();
        if (field == ENTITY_NO_GRAVITY) return !e.hasGravity();
        if (field == ENTITY_SILENT) return e.isSilent();
        if (field == ENTITY_TICKS_FROZEN) return e.getFreezeTicks();
        if (field == ENTITY_AIR_TICKS && e instanceof LivingEntity l) return l.getRemainingAir();
        if ((field == AGEABLE_BABY || field == ZOMBIE_BABY || field == PIGLIN_BABY || field == ZOGLIN_BABY)
                && e instanceof Ageable a) return !a.isAdult();
        if (field == SLIME_SIZE && e instanceof Slime s) return s.getSize();
        if (field == DROPPED_ITEM && e instanceof Item item) return item.getItemStack();
        if (field == ITEMFRAME_ITEM && e instanceof ItemFrame frame) return frame.getItem();
        if (field == ITEM_DISPLAY_ITEMSTACK && e instanceof ItemDisplay display) return display.getItemStack();
        if (field == COW_VARIANT && e instanceof Cow cow) return cow.getVariant();
        if (field == CHICKEN_VARIANT && e instanceof Chicken chicken) return chicken.getVariant();
        if (field == PIG_VARIANT && e instanceof Pig pig) return pig.getVariant();
        return field.getDefault();
    }

    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
        EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);

    static void respawn(Entity e, Player viewer) {
        int id = e.getEntityId();
        var at = e.getLocation();
        var packets = new ArrayList<byte[]>();
        int data = e instanceof FallingBlock block ? nativehost.Blocks.id(block.getBlockData().getAsString()) : 0;
        packets.add(Packets.add(id, e.getUniqueId(), e.getType(), at, at.getYaw(), data, e.getVelocity()));
        ByteBuf fields = encode(e);
        try { packets.add(Packets.metadata(id, fields)); }
        finally { fields.release(); }
        var equipment = e instanceof LivingEntity living ? living.getEquipment() : null;
        if (equipment != null) {
            var items = new LinkedHashMap<Integer,ItemStack>();
            for (int i = 0; i < SLOTS.size(); i++) {
                ItemStack stack = equipment.getItem(SLOTS.get(i));
                if (stack != null && !stack.isEmpty()) items.put(i, stack);
            }
            if (!items.isEmpty()) packets.add(Packets.equipment(id, items));
            packets.add(Packets.head(id, at.getYaw()));
        }
        Packets.bundle(viewer, packets);
    }
}
