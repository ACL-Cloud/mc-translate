package nativehost;

import static nativehost.Convert.*;

import java.util.List;
import org.bukkit.Location;
import org.mockbukkit.mockbukkit.world.WorldBorderMock;

/** The border of a server world. */
final class NBorder extends WorldBorderMock {
    private final NWorld world;

    NBorder(NWorld w) {
        super(w);
        world = w;
    }

    /** x, z, size, damage per block, buffer, warning blocks. */
    private List<Object> get() { return list(Host.call("w.border", world.getName())); }
    private boolean ready() { return world != null; }

    @Override public Location getCenter() { List<Object> b = get(); return new Location(world, d(b.get(0)), 0, d(b.get(1))); }
    @Override public void setCenter(double x, double z) { if (ready()) Host.call("w.setborder", world.getName(), x, z, null); }
    @Override public void setCenter(Location l) { setCenter(l.getX(), l.getZ()); }
    @Override public double getSize() { return d(get().get(2)); }
    @Override public void setSize(double s) { if (ready()) Host.call("w.setborder", world.getName(), null, null, s); }
    @Override public int getWarningDistance() { return i(get().get(3)); }
    @Override
    public boolean isInside(Location l) {
        List<Object> b = get();
        double r = d(b.get(2)) / 2, x = d(b.get(0)), z = d(b.get(1));
        return l.getWorld() == world && l.getX() >= x - r && l.getX() < x + r && l.getZ() >= z - r && l.getZ() < z + r;
    }
}
