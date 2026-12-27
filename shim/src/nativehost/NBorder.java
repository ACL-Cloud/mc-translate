package nativehost;

import static nativehost.Convert.*;

import io.papermc.paper.event.world.border.WorldBorderBoundsChangeEvent;
import io.papermc.paper.event.world.border.WorldBorderCenterChangeEvent;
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

    private List<Object> get() { return list(Host.call("w.border", world.getName())); }
    private double get(int n) { return world == null ? 0 : d(get().get(n)); }
    /** Nothing before the end of the base constructor: the server has its own values. */
    private void set(String what, Object... v) {
        if (world == null) return;
        Object[] a = new Object[v.length + 2];
        a[0] = world.getName();
        a[1] = what;
        System.arraycopy(v, 0, a, 2, v.length);
        Host.call("w.setborder", a);
    }

    @Override public Location getCenter() { List<Object> b = get(); return new Location(world, d(b.get(0)), 0, d(b.get(1))); }
    @Override public void setCenter(double x, double z) {
        if (world == null) return;
        double max = getMaxCenterCoordinate();
        var e = new WorldBorderCenterChangeEvent(world, this, getCenter(), new Location(world, Math.clamp(x, -max, max), 0, Math.clamp(z, -max, max)));
        if (e.callEvent()) set("center", e.getNewCenter().getX(), e.getNewCenter().getZ());
    }
    @Override public void setCenter(Location l) { setCenter(l.getX(), l.getZ()); }
    @Override public double getSize() { return get(2); }
    @Override public void setSize(double s) { changeSize(s, 0); }
    @Override public void changeSize(double size, long ticks) {
        if (world == null) return;
        var e = new WorldBorderBoundsChangeEvent(world, this, ticks <= 0 ? WorldBorderBoundsChangeEvent.Type.INSTANT_MOVE : WorldBorderBoundsChangeEvent.Type.STARTED_MOVE,
            getSize(), Math.clamp(size, 1, getMaxSize()), Math.max(0, ticks));
        if (e.callEvent()) set("size", e.getNewSize(), e.getDurationTicks());
    }
    @Override public int getWarningDistance() { return (int) get(3); }
    @Override public void setWarningDistance(int v) { set("distance", v); }
    @Override public int getWarningTimeTicks() { return (int) get(4); }
    @Override public void setWarningTimeTicks(int v) { set("time", v); }
    @Override public double getDamageBuffer() { return get(5); }
    @Override public void setDamageBuffer(double v) { set("buffer", v); }
    @Override public double getDamageAmount() { return get(6); }
    @Override public void setDamageAmount(double v) { set("amount", v); }
    @Override
    public boolean isInside(Location l) {
        List<Object> b = get();
        double r = d(b.get(2)) / 2, x = d(b.get(0)), z = d(b.get(1));
        return l.getWorld() == world && l.getX() >= x - r && l.getX() < x + r && l.getZ() >= z - r && l.getZ() < z + r;
    }
}
