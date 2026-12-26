package net.minecraft.world.level;

/** Link from server names to the API object. */
public abstract class Level {
    private final org.bukkit.World world;
    protected Level(org.bukkit.World world) { this.world = world; }
    public org.bukkit.World getWorld() { return world; }
}
