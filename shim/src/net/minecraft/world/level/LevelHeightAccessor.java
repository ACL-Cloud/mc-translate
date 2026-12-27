package net.minecraft.world.level;

public interface LevelHeightAccessor {
    int getMinY();
    int getHeight();
    default int getMaxY() { return getMinY()+getHeight()-1; }
    default int getSectionIndex(int y) { return (y-getMinY())>>4; }
}
