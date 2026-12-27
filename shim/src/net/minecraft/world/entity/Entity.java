package net.minecraft.world.entity;

import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;

/** Link from server names to the API object. */
public abstract class Entity {
    protected static final EntityDataAccessor<Byte> DATA_SHARED_FLAGS_ID = new EntityDataAccessor<>(0);
    private final org.bukkit.entity.Entity bukkit;
    protected Entity(org.bukkit.entity.Entity bukkit) { this.bukkit = bukkit; }
    public org.bukkit.entity.Entity getBukkitEntity() { return bukkit; }
    public int getId() { return bukkit.getEntityId(); }
    public java.util.UUID getUUID() { return bukkit.getUniqueId(); }
    public SynchedEntityData getEntityData() { return new SynchedEntityData(bukkit); }
    public String getEncodeId() { return bukkit.getType().getKey().toString(); }
    public void saveWithoutId(net.minecraft.world.level.storage.ValueOutput out) {
        var tag = out.tag();
        tag.putBoolean("Silent", bukkit.isSilent());
        tag.putBoolean("Glowing", bukkit.isGlowing());
        tag.putBoolean("Invulnerable", bukkit.isInvulnerable());
        tag.putBoolean("NoGravity", !bukkit.hasGravity());
        tag.putBoolean("CustomNameVisible", bukkit.isCustomNameVisible());
        tag.putFloat("FallDistance", bukkit.getFallDistance());
        if (bukkit instanceof org.bukkit.entity.Mob mob) tag.putBoolean("NoAI", !mob.hasAI());
        var tags = bukkit.getScoreboardTags();
        if (!tags.isEmpty()) tag.raw().put("Tags", new ArrayList<>(tags));
        long high = getUUID().getMostSignificantBits(), low = getUUID().getLeastSignificantBits();
        tag.putIntArray("UUID", new int[]{(int)(high >>> 32), (int)high, (int)(low >>> 32), (int)low});
        var pos = bukkit.getLocation();
        tag.raw().put("Pos", new ArrayList<>(java.util.List.of(pos.getX(), pos.getY(), pos.getZ())));
        tag.putShort("Fire", (short) bukkit.getFireTicks());
        if (bukkit instanceof org.bukkit.entity.LivingEntity living) tag.putFloat("Health", (float) living.getHealth());
        if (bukkit.getCustomName() != null) tag.putString("CustomName", bukkit.getCustomName());
        var data = new org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer(bukkit.getPersistentDataContainer());
        if (!data.getRaw().isEmpty()) tag.put("BukkitValues", data.toTagCompound());
    }
    public void load(net.minecraft.world.level.storage.ValueInput in) {
        var tag = in.tag();
        if (tag.contains("Silent") && tag.getBoolean("Silent") != bukkit.isSilent()) bukkit.setSilent(tag.getBoolean("Silent"));
        if (tag.contains("Glowing") && tag.getBoolean("Glowing") != bukkit.isGlowing()) bukkit.setGlowing(tag.getBoolean("Glowing"));
        if (tag.contains("Invulnerable") && tag.getBoolean("Invulnerable") != bukkit.isInvulnerable()) bukkit.setInvulnerable(tag.getBoolean("Invulnerable"));
        if (tag.contains("NoGravity") && tag.getBoolean("NoGravity") == bukkit.hasGravity()) bukkit.setGravity(!tag.getBoolean("NoGravity"));
        if (tag.contains("CustomNameVisible") && tag.getBoolean("CustomNameVisible") != bukkit.isCustomNameVisible())
            bukkit.setCustomNameVisible(tag.getBoolean("CustomNameVisible"));
        if (tag.contains("FallDistance") && tag.getFloat("FallDistance") != bukkit.getFallDistance()) bukkit.setFallDistance(tag.getFloat("FallDistance"));
        if (bukkit instanceof org.bukkit.entity.Mob mob && tag.contains("NoAI") && tag.getBoolean("NoAI") == mob.hasAI())
            mob.setAI(!tag.getBoolean("NoAI"));
        if (tag.getList("Tags") != null) {
            var list = tag.getList("Tags");
            var wanted = new HashSet<String>();
            for (int i = 0; i < list.size(); i++) wanted.add(list.getString(i));
            for (String old : new HashSet<>(bukkit.getScoreboardTags())) if (!wanted.remove(old)) bukkit.removeScoreboardTag(old);
            wanted.forEach(bukkit::addScoreboardTag);
        }
        if (tag.contains("Fire") && tag.getShort("Fire") != bukkit.getFireTicks()) bukkit.setFireTicks(tag.getShort("Fire"));
        if (bukkit instanceof org.bukkit.entity.LivingEntity living && tag.contains("Health") && tag.getFloat("Health") != (float) living.getHealth())
            living.setHealth(tag.getFloat("Health"));
        String name = tag.contains("CustomName") ? tag.getString("CustomName") : null;
        if (!java.util.Objects.equals(name, bukkit.getCustomName())) bukkit.setCustomName(name);
        if (tag.getCompound("BukkitValues") != null) {
            var data = new org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer(bukkit.getPersistentDataContainer());
            var values = tag.getCompound("BukkitValues");
            if (!values.equals(data.toTagCompound())) {
                data.getRaw().clear();
                data.putAll(values);
            }
        }
    }
}
