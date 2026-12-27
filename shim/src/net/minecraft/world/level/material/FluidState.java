package net.minecraft.world.level.material;

public record FluidState(Fluid getType) { public boolean isEmpty() { return getType==Fluids.EMPTY; } }
