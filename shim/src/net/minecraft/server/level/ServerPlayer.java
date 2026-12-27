package net.minecraft.server.level;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;

public class ServerPlayer extends Player {
    public ServerGamePacketListenerImpl connection;
    public ServerPlayer(org.bukkit.entity.Player bukkit, Connection c) {
        super(bukkit);
        gameMode=new ServerPlayerGameMode(bukkit);
        connection = new ServerGamePacketListenerImpl(c, this);
    }
    public final ServerPlayerGameMode gameMode;
    @Override public org.bukkit.craftbukkit.entity.CraftPlayer getBukkitEntity() {
        return (org.bukkit.craftbukkit.entity.CraftPlayer)super.getBukkitEntity();
    }
    public ServerLevel level() { return ((org.bukkit.craftbukkit.CraftWorld)getBukkitEntity().getWorld()).getHandle(); }
    public float getHealth() { return (float)getBukkitEntity().getHealth(); }
    public boolean isInvisible() { return getBukkitEntity().isInvisible(); }
    public float getYHeadRot() { return getBukkitEntity().getLocation().getYaw(); }
    public net.minecraft.world.phys.Vec3 position() {
        var p=getBukkitEntity().getLocation();
        return new net.minecraft.world.phys.Vec3(p.getX(),p.getY(),p.getZ());
    }
    public net.minecraft.world.entity.ai.attributes.AttributeInstance getAttribute(net.minecraft.core.Holder<org.bukkit.attribute.Attribute> key) {
        var a=getBukkitEntity().getAttribute(key.value());
        return a==null ? null : new net.minecraft.world.entity.ai.attributes.AttributeInstance(a.getValue());
    }
}
