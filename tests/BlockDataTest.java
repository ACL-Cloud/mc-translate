import java.nio.file.*;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.*;
import org.bukkit.block.BlockFace;
import java.lang.reflect.*;
import org.mockbukkit.mockbukkit.MockBukkit;

/** BlockDataTest FILE: every "block[property=value]" of the file must be understood and written back. */
public class BlockDataTest {
    public static void main(String[] a) throws Exception {
        MockBukkit.mock();
        int bad = 0;
        Map<String, Set<String>> seen = new TreeMap<>();
        List<String> states = Files.readAllLines(Path.of(a[0]));
        Map<String, IntSummaryStatistics> bounds = new HashMap<>();
        for (String s : states) {
            try {
                BlockData parsed = Bukkit.createBlockData(s);
                String back = parsed.getAsString();
                String want = s.substring(s.indexOf('[') + 1, s.length() - 1);
                if (s.contains("[") && !back.contains(want)) throw new IllegalStateException("written as " + back);
                if (!parsed.getAsString(true).equals(s)) throw new AssertionError("explicit properties");
                if (want.matches("[a-z_]+=[0-9]+")) {
                    String[] pair = want.split("=");
                    String key = parsed.getMaterial() + "." + pair[0].replace("_", "");
                    bounds.computeIfAbsent(key, k -> new IntSummaryStatistics()).accept(Integer.parseInt(pair[1]));
                }
                BlockData full = Bukkit.createBlockData(back);
                if (!full.equals(parsed) || full.hashCode() != parsed.hashCode() || !full.matches(parsed))
                    throw new AssertionError("round trip");
                BlockData copy = parsed.clone();
                if (copy == parsed || !copy.equals(parsed) || !copy.getAsString(true).equals(s)
                        || !parsed.getClass().isInstance(copy)) throw new AssertionError("clone");
            } catch (Throwable t) {
                bad++;
                seen.computeIfAbsent(s.replaceAll(".*\\[|=.*", "") + ": " + t.toString().replaceAll("'.*?'|written as .*", "").replaceAll(" to .*", ""), k -> new TreeSet<>()).add(s.replaceAll("minecraft:|\\[.*", ""));
            }
        }
        int blocks = 0, getters = 0;
        for (Material m : Material.values()) {
            if (m.isLegacy() || !m.isBlock()) continue;
            blocks++;
            try {
                var data = m.createBlockData();
                if (m.data.isInterface() && !m.data.isInstance(data)) throw new AssertionError(m.data + " got " + data.getClass());
                if (!data.equals(Bukkit.createBlockData(m.getKey().toString())))
                    throw new AssertionError("defaults " + data.getAsString());
                Class<?> api = m.data.isInterface() ? m.data : BlockData.class;
                for (Method method : api.getMethods()) {
                    if (method.getParameterCount() != 0 || Modifier.isStatic(method.getModifiers())
                            || !method.getName().matches("(get|is|has|requires).*")) continue;
                    try {
                        Object value = method.invoke(data);
                        checkBounds(data, api, method.getName(), value, bounds);
                        getters++;
                    } catch (InvocationTargetException e) {
                        throw new AssertionError(method.getName() + " " + e.getCause());
                    }
                }
            } catch (Throwable t) {
                bad++;
                seen.computeIfAbsent(t.toString(), k -> new TreeSet<>()).add(m.name());
            }
        }
        if (!Bukkit.createBlockData("bricks[]").equals(Material.BRICKS.createBlockData())) throw new AssertionError("empty brackets");
        try {
            checkEdits();
        } catch (Throwable t) {
            bad++;
            t.printStackTrace();
        }
        System.out.println(states.size() + " states, " + blocks + " blocks, " + getters + " getters");
        seen.forEach((k, v) -> System.out.println(k + " " + v.size() + " " + v.stream().limit(8).toList()));
        System.out.println(bad + " wrong");
        System.exit(bad == 0 ? 0 : 1);
    }

    private static void checkBounds(BlockData data, Class<?> api, String name, Object value,
                                    Map<String, IntSummaryStatistics> bounds) throws ReflectiveOperationException {
        boolean maximum = name.startsWith("getMaximum");
        if (!maximum && !name.startsWith("getMinimum")) return;
        String property = name.substring("getMaximum".length());
        var range = bounds.get(data.getMaterial() + "." + property.toLowerCase(Locale.ROOT));
        if (range == null) return;
        if (!value.equals(maximum ? range.getMax() : range.getMin()))
            throw new AssertionError(name + " returned " + value + " for " + range);
        if (!maximum) return;

        Method setter = api.getMethod("set" + property, int.class);
        Method getter = api.getMethod("get" + property);
        var copy = data.clone();
        for (int n : new int[]{range.getMin(), range.getMax()}) {
            setter.invoke(copy, n);
            if (!getter.invoke(copy).equals(n)) throw new AssertionError("setter " + name);
        }
        for (int n : new int[]{range.getMin() - 1, range.getMax() + 1}) {
            try {
                setter.invoke(copy, n);
                throw new AssertionError(property + " accepted " + n);
            } catch (InvocationTargetException e) {
                if (!(e.getCause() instanceof IllegalArgumentException)) throw e;
            }
        }
    }

    private static void checkEdits() {
        Snow snow = (Snow) Material.SNOW.createBlockData();
        if (snow.getLayers() != 1) throw new AssertionError("snow default");
        Snow copy = (Snow) snow.clone();
        copy.setLayers(8);
        if (snow.getLayers() != 1 || copy.getLayers() != 8 || copy.equals(snow)) throw new AssertionError("snow clone");
        for (int layers : new int[]{0, 9}) {
            try {
                Bukkit.createBlockData("minecraft:snow[layers=" + layers + "]");
                throw new AssertionError("accepted " + layers + " layers");
            } catch (IllegalArgumentException expected) {}
        }

        SeaPickle pickles = (SeaPickle) Material.SEA_PICKLE.createBlockData();
        if (!pickles.isWaterlogged() || pickles.getPickles() != 1) throw new AssertionError("pickle defaults");
        pickles.setPickles(4);
        pickles.setWaterlogged(false);
        BlockData patch = Bukkit.createBlockData("minecraft:sea_pickle[waterlogged=true]");
        SeaPickle merged = (SeaPickle) pickles.merge(patch);
        if (merged.getPickles() != 4 || !merged.isWaterlogged() || pickles.isWaterlogged()
                || !merged.matches(patch) || pickles.matches(patch) || patch.matches(merged))
            throw new AssertionError("partial merge");

        Wall wall = (Wall) Bukkit.createBlockData("minecraft:cobblestone_wall[west=tall,east=low]");
        if (wall.getHeight(BlockFace.WEST) != Wall.Height.TALL || wall.getHeight(BlockFace.EAST) != Wall.Height.LOW)
            throw new AssertionError("wall heights");
        wall.setHeight(BlockFace.NORTH, Wall.Height.NONE);
        if (!wall.getAsString(true).equals("minecraft:cobblestone_wall[east=low,north=none,west=tall]"))
            throw new AssertionError(wall.getAsString(true));
    }
}
