package net.minecraft.world.level.border;

public record WorldBorder(org.bukkit.WorldBorder border) {
    public double getSize() { return border.getSize(); }
    public double getCenterX() { return border.getCenter().getX(); }
    public double getCenterZ() { return border.getCenter().getZ(); }
}
