package nativehost;

import static nativehost.Convert.*;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.block.BlockMock;

/** A block position: every read and write goes to the server. */
public class NBlock extends BlockMock {
    private final NWorld world;
    private final int x, y, z;

    protected NBlock(NWorld world, int x, int y, int z) {
        super(Material.AIR, new Location(world, x, y, z));
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** The block being placed: plugins see it in the world before the server has put it there. */
    record Placing(NBlock at, String state) {}
    static Placing placing;

    private String state() {
        Placing p = placing;
        if (p != null && p.at.equals(this) && Host.server.isPrimaryThread()) return p.state;
        return world == null ? "minecraft:air" : Blocks.text(Blocks.at(world.getName(), x, y, z));
    }

    private void put(String text, boolean physics) {
        int id = Blocks.id(text);
        if (id < 0) throw new IllegalArgumentException("Unknown block " + text);
        if (placing != null && placing.at.equals(this)) placing = null;
        Blocks.set(world.getName(), x, y, z, id, physics);
    }

    private static Material material(String state) {
        int p = state.indexOf('[');
        Material m = Material.matchMaterial(p < 0 ? state : state.substring(0, p));
        return m == null ? Material.AIR : m;
    }

    @Override public Location getLocation() { return new Location(world, x, y, z); }
    @Override public Material getType() { return material(state()); }
    @Override public BlockData getBlockData() { return Host.server.createBlockData(state()); }
    @Override public void setType(Material m) { setType(m, true); }
    @Override public void setType(Material m, boolean physics) { put(m.getKey().toString(), physics); }
    @Override public void setBlockData(BlockData d) { setBlockData(d, true); }
    @Override public void setBlockData(BlockData d, boolean physics) { put(d.getAsString(), physics); }
    @Override public boolean isEmpty() { return getType().isAir(); }
    @Override public boolean isLiquid() { Material m = getType(); return m == Material.WATER || m == Material.LAVA; }
    @Override public boolean isSolid() { return getType().isSolid(); }
    @Override public boolean isPassable() { return !getType().isSolid(); }
    @Override public boolean breakNaturally() { boolean r = b(Host.call("b.break", world.getName(), x, y, z)); Blocks.forget(); return r; }
    @Override public boolean breakNaturally(ItemStack tool) { return breakNaturally(); }
    @Override public boolean equals(Object o) { return o instanceof NBlock b && b.world == world && b.x == x && b.y == y && b.z == z; }
    @Override public int hashCode() { return Objects.hash(world.getName(), x, y, z); }
    Object request(String op,Object... args) {
        Object[] a=new Object[args.length+4];
        a[0]=world.getName(); a[1]=x; a[2]=y; a[3]=z;
        System.arraycopy(args,0,a,4,args.length);
        return Host.call("w."+op,a);
    }
    @Override public byte getLightFromSky() { return (byte)i(request("sky")); }
    @Override public byte getLightFromBlocks() { return (byte)i(request("light")); }
    @Override public org.mockbukkit.mockbukkit.persistence.PersistentDataContainerMock tileData() {
        return new org.mockbukkit.mockbukkit.persistence.PersistentDataContainerMock(() -> NStates.data(this));
    }
    @Override public void setState(org.mockbukkit.mockbukkit.block.state.BlockStateMock s) { NStates.keep(this, s); }
    @Override public org.bukkit.block.BlockState getState() { return getState(true); }
    @Override public org.bukkit.block.BlockState getState(boolean snapshot) {
        return NStates.read(this);
    }
}
