package nativehost;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The blocks of the server, by name and by number, and what stands where. */
public final class Blocks {
    /** One block: its first state, its default one, and its properties with their values in order. */
    public static final class Def {
        public final String name;
        public final int first, count, normal, opacity, color;
        public final Map<String, List<String>> props = new LinkedHashMap<>();
        public final float hardness, resistance, slipperiness;
        public final String piston;
        final int flags;
        final byte[] light;

        Def(List<Object> o) {
            name = (String) o.get(0); first = Convert.i(o.get(1)); normal = Convert.i(o.get(2));
            int n = 1;
            for (String p : ((String) o.get(3)).split(";")) {
                if (p.isEmpty()) continue;
                List<String> v = List.of(p.substring(p.indexOf('=') + 1).split(","));
                props.put(p.substring(0, p.indexOf('=')), v);
                n *= v.size();
            }
            count = n; flags = Convert.i(o.get(4));
            hardness = (float) Convert.d(o.get(5)); resistance = (float) Convert.d(o.get(6)); slipperiness = (float) Convert.d(o.get(7));
            opacity = Convert.i(o.get(8)); color = Convert.i(o.get(9)); piston = (String) o.get(10); light = (byte[]) o.get(11);
        }
        private boolean flag(int i) { return (flags >> i & 1) != 0; }
        public boolean air() { return flag(0); }
        public boolean liquid() { return flag(1); }
        public boolean solid() { return flag(2); }
        public boolean fullCube() { return flag(3); }
        public boolean opaque() { return flag(4); }
        public boolean randomTicks() { return flag(5); }
        public boolean burnable() { return flag(6); }
        public boolean toolRequired() { return flag(7); }
        public boolean replaceable() { return flag(8); }
        public boolean entity() { return flag(9); }
        public int light(int id) { return light[id - first]; }
        /** Values of a state, by property. */
        public Map<String, String> values(int id) {
            String[] v = new String[props.size()];
            int n = id - first, i = v.length;
            List<List<String>> all = new ArrayList<>(props.values());
            while (i-- > 0) { List<String> l = all.get(i); v[i] = l.get(n % l.size()); n /= l.size(); }
            Map<String, String> out = new LinkedHashMap<>();
            for (String k : props.keySet()) out.put(k, v[++i]);
            return out;
        }
    }

    private static final Map<String, Def> NAMES = new HashMap<>();
    private static Def[] states;
    private static String[] texts;

    private Blocks() {}

    private static synchronized void load() {
        if (states != null) return;
        int n = 0;
        for (Object o : Convert.list(Host.call("blocks"))) { Def d = new Def(Convert.list(o)); NAMES.put(d.name, d); n = Math.max(n, d.first + d.count); }
        Def[] all = new Def[n];
        for (Def d : NAMES.values()) Arrays.fill(all, d.first, d.first + d.count, d);
        texts = new String[n];
        states = all;
    }

    public static Def of(String name) { if (states == null) load(); return NAMES.get(name.startsWith("minecraft:") ? name.substring(10) : name); }
    /** In the order of the registry. */
    static java.util.List<Def> sorted() { if (states == null) load(); return NAMES.values().stream().sorted(java.util.Comparator.comparingInt(d -> d.first)).toList(); }
    public static Def of(int id) { if (states == null) load(); return states[id]; }

    /** Full text of a state: "minecraft:oak_log[axis=y]". */
    public static String text(int id) {
        Def d = of(id);
        String s = texts[id];
        if (s != null) return s;
        StringBuilder b = new StringBuilder("minecraft:").append(d.name);
        char c = '[';
        for (var e : d.values(id).entrySet()) { b.append(c).append(e.getKey()).append('=').append(e.getValue()); c = ','; }
        return texts[id] = c == '[' ? b.toString() : b.append(']').toString();
    }

    /** Number of a state from its text; what the text leaves out has its default value. -1 when there is no such state. */
    public static int id(String text) {
        int p = text.indexOf('[');
        Def d = of((p < 0 ? text : text.substring(0, p)).toLowerCase(java.util.Locale.ROOT));
        if (d == null) return -1;
        if (p < 0 || p + 2 >= text.length()) return d.normal;
        Map<String, String> v = d.values(d.normal);
        for (String s : text.substring(p + 1, text.length() - 1).split(",")) {
            int e = s.indexOf('=');
            if (e < 0 || v.replace(s.substring(0, e).trim(), s.substring(e + 1).trim()) == null) return -1;
        }
        return id(d, v);
    }
    public static int id(Def d, Map<String, String> values) {
        int n = 0;
        for (var e : d.props.entrySet()) {
            int i = e.getValue().indexOf(values.get(e.getKey()));
            if (i < 0) return -1;
            n = n * e.getValue().size() + i;
        }
        return d.first + n;
    }

    // --- What stands where. A section read several times in a tick is asked once as a whole. ---

    private record Key(String world, int x, int y, int z) {}
    private static final class Section { int reads; byte[] ids; }
    private static final Map<Key, Section> SECTIONS = new HashMap<>();
    private static int tick = -1;

    public static synchronized int at(String world, int x, int y, int z) {
        if (tick != Main.ticks) { SECTIONS.clear(); tick = Main.ticks; }
        Section s = SECTIONS.computeIfAbsent(new Key(world, x >> 4, y >> 4, z >> 4), k -> new Section());
        if (s.ids == null) {
            if (++s.reads < 6) return ByteBuffer.wrap((byte[]) Host.call("w.ids", world, x, y, z, 1, 1, 1)).getShort() & 0xffff;
            s.ids = (byte[]) Host.call("w.ids", world, x & ~15, y & ~15, z & ~15, 16, 16, 16);
        }
        int i = index(x, y, z);
        return (s.ids[i] & 255) << 8 | s.ids[i + 1] & 255;
    }
    private static int index(int x, int y, int z) { return ((y & 15) << 8 | (z & 15) << 4 | x & 15) << 1; }

    public static void set(String world, int x, int y, int z, int id, boolean physics) {
        ByteBuffer b = ByteBuffer.allocate(14).putInt(x).putInt(y).putInt(z).putShort((short) id);
        // With physics the block, and the ones around, can end up different: forget what was read.
        if (physics) { Host.call("w.put", world, b.array(), true); forget(); return; }
        Host.cast("w.put", world, b.array(), false);
        synchronized (Blocks.class) {
            Section s = SECTIONS.get(new Key(world, x >> 4, y >> 4, z >> 4));
            if (s != null && s.ids != null) { int i = index(x, y, z); s.ids[i] = (byte) (id >> 8); s.ids[i + 1] = (byte) id; }
        }
    }
    /** After an event or a command of the server, blocks can have changed. */
    public static synchronized void forget() { SECTIONS.clear(); }
}
