package net.minecraft.world.level.material;

public final class MapColor {
    private static final MapColor[] COLORS = new MapColor[62];
    public static final MapColor NONE=of(0), PLANT=of(7), WATER=of(12);
    public final int col;
    private MapColor(int index) { col=index==0 ? 0 : org.bukkit.map.MapPalette.getColor((byte)(index*4+2)).getRGB()&0xffffff; }
    public static MapColor of(int index) {
        if (index<0 || index>=COLORS.length) return NONE;
        return COLORS[index]==null ? COLORS[index]=new MapColor(index) : COLORS[index];
    }
}
