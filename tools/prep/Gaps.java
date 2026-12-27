import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;

/** API methods that plugins call and that still answer "not implemented" here: Gaps CLASSES JAR... Prints: how many plugins, method, implementations, plugins. */
public final class Gaps {
    static final class C { String name, sup; List<String> itf = new ArrayList<>(); Map<String, Boolean> methods = new HashMap<>(); Map<String, Set<String>> calls = new HashMap<>(); boolean abstr; }
    static final Map<String, C> all = new HashMap<>();
    static final Set<String> supers(String n, Set<String> out) {
        C c = all.get(n);
        if (c == null || !out.add(n)) return out;
        if (c.sup != null) supers(c.sup, out);
        for (String i : c.itf) supers(i, out);
        return out;
    }
    static void read(byte[] b) {
        C c = new C();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public void visit(int v, int a, String n, String s, String p, String[] i) { c.name = n; c.sup = p; c.abstr = (a & Opcodes.ACC_ABSTRACT) != 0; if (i != null) c.itf.addAll(List.of(i)); all.put(n, c); }
            @Override public MethodVisitor visitMethod(int a, String n, String d, String s, String[] e) {
                if ((a & Opcodes.ACC_ABSTRACT) != 0) return null;
                c.methods.put(n + d, false);
                return new MethodVisitor(Opcodes.ASM9) {
                    int calls; boolean gap;
                    @Override public void visitTypeInsn(int op, String t) { if (t.endsWith("/UnimplementedOperationException")) gap = true; }
                    @Override public void visitMethodInsn(int op, String o, String m, String x, boolean f) { if (!m.equals("<init>")) calls++; c.calls.computeIfAbsent(n + d, k -> new HashSet<>()).add(o + "." + m + x); }
                    @Override public void visitInvokeDynamicInsn(String m, String x, Handle h, Object... args) { for (Object g : args) if (g instanceof Handle q) c.calls.computeIfAbsent(n + d, k -> new HashSet<>()).add(q.getOwner() + "." + q.getName() + q.getDesc()); }
                    // Checks of the arguments may come first; anything longer has a use.
                    @Override public void visitEnd() { if (gap && calls < 4) c.methods.put(n + d, true); }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
    /** Whether this method of this type ends up asking the server something. */
    static boolean asks(String type, String m, Set<String> seen) {
        C k = all.get(type);
        while (k != null && !k.methods.containsKey(m)) k = all.get(k.sup);
        if (k == null) for (String t : supers(type, new LinkedHashSet<>())) if (all.get(t).methods.containsKey(m)) { k = all.get(t); break; }
        if (k == null || !seen.add(type + "." + m)) return false;
        if (k.name.startsWith("nativehost") || k.name.startsWith("org/bukkit/craftbukkit")) return true;
        Set<String> own = supers(type, new HashSet<>());
        for (String c : k.calls.getOrDefault(m, Set.of())) {
            String o = c.substring(0, c.indexOf('.')), n = c.substring(c.indexOf('.') + 1);
            if (o.startsWith("nativehost") || o.endsWith("$EntityLink") || asks(own.contains(o) ? type : o, n, seen)) return true;
        }
        return false;
    }
    public static void main(String[] a) throws Exception {
        for (String cp : a[0].split(":")) {
            if (Files.isDirectory(Path.of(cp))) try (var s = Files.walk(Path.of(cp))) { for (Path p : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) read(Files.readAllBytes(p)); }
            else try (ZipFile z = new ZipFile(cp)) { for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) if (e.getName().endsWith(".class") && !e.getName().startsWith("META-INF")) read(z.getInputStream(e).readAllBytes()); }
        }
        // API type + method -> the classes where a call ends in a gap.
        Map<String, Set<String>> gaps = new HashMap<>();
        Set<String> parents = new HashSet<>();
        for (C c : all.values()) if (c.sup != null) parents.add(c.sup);
        for (C c : all.values()) {
            if (c.abstr || !(c.name.startsWith("org/mockbukkit") || c.name.startsWith("nativehost") || c.name.startsWith("org/bukkit/craftbukkit"))) continue;
            Set<String> done = new HashSet<>();
            for (C k = c; k != null; k = all.get(k.sup)) for (var m : k.methods.entrySet()) if (done.add(m.getKey()) && m.getValue())
                for (String t : supers(c.name, new HashSet<>())) gaps.computeIfAbsent(t + "." + m.getKey(), x -> new TreeSet<>()).add(c.name.substring(c.name.lastIndexOf('/') + 1));
        }
        // With -Donly=TYPE,...: what these types inherit from the simulated server without passing it on, instead.
        if (System.getProperty("only") != null) {
            gaps.clear();
            for (String t : System.getProperty("only").split(",")) {
                Set<String> done = new HashSet<>();
                for (C k = all.get(t); k != null; k = all.get(k.sup)) for (String m : k.methods.keySet()) if (done.add(m) && !asks(t, m, new HashSet<>()))
                    for (String x : supers(t, new HashSet<>())) gaps.computeIfAbsent(x + "." + m, y -> new TreeSet<>()).add(t.substring(t.lastIndexOf('/') + 1));
            }
        }
        Map<String, Set<String>> used = new TreeMap<>();
        for (int i = 1; i < a.length; i++) {
            String plugin = Path.of(a[i]).getFileName().toString().replace(".jar", "");
            try (ZipFile z = new ZipFile(a[i])) {
                for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) {
                    if (!e.getName().endsWith(".class")) continue;
                    try {
                        new ClassReader(z.getInputStream(e).readAllBytes()).accept(new ClassVisitor(Opcodes.ASM9) {
                            @Override public MethodVisitor visitMethod(int x, String n, String d, String s, String[] ex) {
                                return new MethodVisitor(Opcodes.ASM9) {
                                    void use(String o, String m) { if (gaps.containsKey(o + "." + m)) used.computeIfAbsent(o + "." + m, k -> new TreeSet<>()).add(plugin); }
                                    @Override public void visitMethodInsn(int op, String o, String m, String x, boolean f) { use(o, m + x); }
                                    @Override public void visitInvokeDynamicInsn(String m, String x, Handle h, Object... args) { for (Object g : args) if (g instanceof Handle q) use(q.getOwner(), q.getName() + q.getDesc()); }
                                };
                            }
                        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    } catch (RuntimeException x) { }
                }
            }
        }
        used.entrySet().stream().sorted((x, y) -> y.getValue().size() - x.getValue().size()).forEach(e -> {
            var g = gaps.get(e.getKey());
            System.out.println(e.getValue().size() + "\t" + e.getKey() + "\t" + g.size() + " " + g.stream().limit(4).toList() + "\t" + e.getValue().stream().limit(12).toList());
        });
    }
}
