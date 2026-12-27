package net.minecraft.core;

public class BlockPos {
    public static final BlockPos ZERO = new BlockPos(0,0,0);
    private int x,y,z;
    public BlockPos(int x,int y,int z) { this.x=x; this.y=y; this.z=z; }
    public int getX() { return x; }
    public int getY() { return y; }
    public int getZ() { return z; }
    public long asLong() { return ((long)x<<38) | ((z&0x3ffffffL)<<12) | (y&4095); }
    public int hashCode() { return Long.hashCode(asLong()); }
    public boolean equals(Object o) { return o instanceof BlockPos b && b.x==x && b.y==y && b.z==z; }
    public MutableBlockPos mutable() { return new MutableBlockPos().set(x,y,z); }
    public static final class MutableBlockPos extends BlockPos {
        public MutableBlockPos() { super(0,0,0); }
        public MutableBlockPos set(int x,int y,int z) {
            super.x=x; super.y=y; super.z=z;
            return this;
        }
        public MutableBlockPos setY(int y) { super.y=y; return this; }
        public MutableBlockPos move(Direction d) { return setY(getY()+(d==Direction.UP?1:-1)); }
    }
}
