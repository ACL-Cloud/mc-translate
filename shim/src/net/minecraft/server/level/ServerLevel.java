package net.minecraft.server.level;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import nativehost.Blocks;

public class ServerLevel extends net.minecraft.world.level.Level {
    public ServerLevel(org.bukkit.World world) { super(world); }
    public BlockEntity getBlockEntity(BlockPos pos) {
        var block = new BlockEntity(getWorld().getName(), pos.getX(), pos.getY(), pos.getZ());
        return Blocks.of(block.getBlockState().id()).entity() ? block : null;
    }
    @Override public org.bukkit.craftbukkit.CraftWorld getWorld() { return (org.bukkit.craftbukkit.CraftWorld)super.getWorld(); }
    public net.minecraft.server.MinecraftServer getServer() { return net.minecraft.server.MinecraftServer.getServer(); }
    public net.minecraft.world.level.border.WorldBorder getWorldBorder() { return new net.minecraft.world.level.border.WorldBorder(getWorld().getWorldBorder()); }
    public net.minecraft.world.level.chunk.PalettedContainerFactory palettedContainerFactory() { return new net.minecraft.world.level.chunk.PalettedContainerFactory(); }
    public net.minecraft.world.level.biome.BiomeManager getBiomeManager() { return new net.minecraft.world.level.biome.BiomeManager(this::getUncachedNoiseBiome); }
    public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getUncachedNoiseBiome(int x,int y,int z) {
        return net.minecraft.world.level.biome.Biome.of(getWorld().getBiome(x<<2,y<<2,z<<2));
    }
    public java.util.List<ServerPlayer> players() {
        return getWorld().getPlayers().stream().map(p -> ((org.bukkit.craftbukkit.entity.CraftPlayer)p).getHandle()).toList();
    }
}
