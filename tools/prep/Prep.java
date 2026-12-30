import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

/**
 * Prepares plugin jars for the compiler: Prep PLATFORM(':'-separated) RENAMES OUT_DIR CAPTURED_DIR JAR...
 * Writes OUT_DIR/pN.jar (classes and services only) and OUT_DIR/missing.txt. Runs on the translation machine only.
 * - classes the server also provides are dropped (the original server gives its own copy first);
 * - a class present in two plugins with other content is renamed in the later one, by whole package;
 * - calls that depend on class loaders go to nativehost.Loading;
 * - constants and interfaces changed since the plugin was written are updated, like the original server does.
 * CAPTURED_DIR/key/ holds jars and classes this plugin loads by itself, seen in a rehearsal.
 */
public final class Prep {
    record Member(String name, String desc) {}
    static final class Info { boolean itf; String parent; String[] interfaces; Set<Member> fields = new HashSet<>(), methods = new HashSet<>(); }
    static final Map<String, Info> platform = new HashMap<>();
    static final Map<String, Map<String, String>> renames = new HashMap<>();
    static final Map<String, Set<String>> missing = new TreeMap<>();
    static final String L = "nativehost/Loading";

    /** Classes this one names as a value, and whether it makes arrays of classes known at run time. */
    private static void literals(byte[] b, Set<String> to, boolean[] arrays) {
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitLdcInsn(Object o) { if (o instanceof Type t && t.getSort() == Type.OBJECT) to.add(t.getInternalName()); }
                    @Override public void visitMethodInsn(int op, String owner, String n, String d, boolean itf) { if (owner.equals("java/lang/reflect/Array") && n.equals("newInstance")) arrays[0] = true; }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
    }
    static final class Plugin { String name, key, properties; ByteArrayOutputStream files = new ByteArrayOutputStream(); String[] presents; Map<String, String> views = new HashMap<>(); Set<String> made = new HashSet<>(); Map<String, String> sums = new TreeMap<>(); Map<String, byte[]> classes = new TreeMap<>(); Map<String, byte[]> services = new TreeMap<>(); Map<String, String> renamed = new HashMap<>(); }

    static Info info(byte[] raw) {
        byte[] b = patch(raw);
        Info i = new Info();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public void visit(int v, int a, String n, String s, String p, String[] f) { i.itf = (a & Opcodes.ACC_INTERFACE) != 0; i.parent = p; i.interfaces = f == null ? new String[0] : f; }
            @Override public FieldVisitor visitField(int a, String n, String d, String s, Object v) { i.fields.add(new Member(n, d)); return null; }
            @Override public MethodVisitor visitMethod(int a, String n, String d, String s, String[] e) { i.methods.add(new Member(n, d)); return null; }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return i;
    }

    static void index(Path p) throws IOException {
        if (Files.isDirectory(p)) {
            try (var s = Files.walk(p)) { for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) platform.putIfAbsent(strip(p.relativize(f).toString()), info(Files.readAllBytes(f))); }
        } else read(Files.newInputStream(p), (n, b) -> { if (n.endsWith(".class") && !n.startsWith("META-INF/")) platform.putIfAbsent(strip(n), info(b)); });
    }
    interface Entry { void at(String name, byte[] b) throws IOException; }
    static void read(InputStream in, Entry e) throws IOException {
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(in))) { for (ZipEntry x; (x = z.getNextEntry()) != null;) if (!x.isDirectory()) e.at(x.getName(), z.readAllBytes()); }
    }
    /** Names a plugin file whatever its owner called it (see also nativehost.PluginLoading). */
    static String key(ZipFile z, File f) throws IOException {
        ZipEntry y = z.getEntry("paper-plugin.yml");
        if (y == null) y = z.getEntry("plugin.yml");
        if (y == null) throw new IOException(f.getName() + ": no plugin.yml");
        return Long.toHexString(y.getCrc()) + "-" + f.length();
    }
    static String strip(String n) { return n.substring(0, n.length() - 6); }

    static void add(Plugin p, InputStream in) throws IOException {
        Map<String, Integer> version = new HashMap<>();
        read(in, (n, b) -> {
            int v = 0;
            if (n.startsWith("META-INF/versions/")) {
                String[] s = n.split("/", 4);
                if (s.length < 4 || !s[2].matches("\\d+") || (v = Integer.parseInt(s[2])) > 25) return;
                n = s[3];
            }
            if (n.endsWith("package-info.class") || n.endsWith("module-info.class")) return;
            if (n.endsWith(".class")) {
                String c;
                try { c = new ClassReader(patch(b)).getClassName(); } catch (RuntimeException x) { return; }
                // The compiler of an old JDK, packed by mistake: the JVM takes its own first, and nothing here compiles.
                if (c.startsWith("com/sun/tools/") || c.startsWith("com/sun/source/") || c.startsWith("jdk/")) return;
                var own = ClassLoader.getSystemResource(c + ".class");
                if (own != null && own.getProtocol().equals("jrt")) return;
                if (!n.equals(c + ".class") || v < version.getOrDefault(c, -1) || v == 0 && p.classes.containsKey(c)) return;
                version.put(c, v);
                p.classes.put(c, patch(b));
            } else if (n.startsWith("META-INF/services/") && b.length > 0) p.services.merge(n, b, (x, y) -> (new String(x) + "\n" + new String(y)).getBytes());
        });
    }

    /** A class the plugin made while running. Two of them can have the same name. */
    static void made(Plugin p, byte[] raw, String sum) {
        byte[] b = patch(raw);
        String n = new ClassReader(b).getClassName(), to = n;
        if (p.classes.containsKey(n) || platform.containsKey(n)) {
            to = n + "$$" + sum.substring(0, 10);
            String self = to;
            ClassWriter w = new ClassWriter(0);
            new ClassReader(b).accept(new ClassRemapper(w, new Remapper(Opcodes.ASM9) { @Override public String map(String x) { return x.equals(n) ? self : x; } }), 0);
            b = w.toByteArray();
        }
        p.classes.put(to, b);
        p.sums.put(sum, to);
    }

    /** The compiler and the class reader accept class files up to version 69; later ones only differ by their number so far. */
    static byte[] patch(byte[] b) {
        if (b.length > 8 && ((b[6] & 255) << 8 | b[7] & 255) > 69) { b = b.clone(); b[6] = 0; b[7] = 69; b[4] = b[5] = 0; }
        return b;
    }

    static boolean has(String c, Member m, boolean field) {
        for (Deque<String> q = new ArrayDeque<>(List.of(c)); !q.isEmpty();) {
            String n = q.pop();
            Info i = platform.get(n);
            // Parent outside of what we know: assume it is there.
            if (i == null) { if (n.startsWith("java/lang/Object") || field && n.startsWith("java/")) continue; return true; }
            if ((field ? i.fields : i.methods).contains(m)) return true;
            if (i.parent != null) q.add(i.parent);
            q.addAll(Arrays.asList(i.interfaces));
        }
        // Interfaces also answer to the methods every object has.
        return !field && OBJECT.contains(m.name);
    }
    static final Set<String> OBJECT = Set.of("equals", "hashCode", "toString", "getClass", "notify", "notifyAll", "wait");

    static byte[] rewrite(Plugin p, byte[] b) {
        ClassReader r = new ClassReader(b);
        ClassWriter w = new ClassWriter(0);
        String self = r.getClassName();
        ClassVisitor v = w;
        if (!p.renamed.isEmpty()) v = new ClassRemapper(v, new Remapper(Opcodes.ASM9) {
            @Override public String map(String n) { return p.renamed.getOrDefault(n, n); }
            @Override public Object mapValue(Object o) {
                if (o instanceof String s && s.length() < 300) {
                    if (p.renamed.containsKey(s)) return p.renamed.get(s);
                    String t = p.renamed.get(s.replace('.', '/'));
                    if (t != null && s.indexOf('/') < 0) return t.replace('/', '.');
                }
                return super.mapValue(o);
            }
        });
        v = new ClassVisitor(Opcodes.ASM9, v) {
            int version;
            @Override public void visit(int ver, int a, String n, String s, String parent, String[] f) {
                version = ver;
                super.visit(ver, a, n, s, "java/net/URLClassLoader".equals(parent) ? "nativehost/Loader" : parent, f);
            }
            // Shrinking tools remove or rename a method and leave its name in the classes written inside it: the builder refuses that.
            @Override public void visitOuterClass(String o, String n, String d) {
                byte[] outer = p.classes.get(o);
                if (outer == null && !platform.containsKey(o)) return;
                if (n != null && outer != null && !info(outer).methods.contains(new Member(n, d))) n = d = null;
                super.visitOuterClass(o, n, d);
            }
            @Override public MethodVisitor visitMethod(int a, String mn, String md, String s, String[] e) {
                if (self.endsWith("lmbda/InternalLambdaFactory") && mn.equals("create") && md.endsWith("/LambdaType;Ljava/lang/invoke/MethodHandle;)Ljava/lang/Object;")) {
                    MethodVisitor m = super.visitMethod(a, mn, md, s, e);
                    String type = Type.getArgumentTypes(md)[0].getInternalName();
                    m.visitCode();
                    m.visitVarInsn(Opcodes.ALOAD, 0); m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, type, "getFunctionClass", "()Ljava/lang/Class;", false);
                    m.visitVarInsn(Opcodes.ALOAD, 0); m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, type, "getMethod", "()Ljava/lang/reflect/Method;", false);
                    m.visitVarInsn(Opcodes.ALOAD, 1);
                    m.visitMethodInsn(Opcodes.INVOKESTATIC, "nativehost/Lambdas", "of", "(Ljava/lang/Class;Ljava/lang/reflect/Method;Ljava/lang/invoke/MethodHandle;)Ljava/lang/Object;", false);
                    m.visitInsn(Opcodes.ARETURN); m.visitMaxs(3, 2); m.visitEnd();
                    return null;
                }
                // The compiler forgets to run <clinit> of an interface below another one with default methods and no <clinit> of its own.
                boolean wake = (r.getAccess() & Opcodes.ACC_INTERFACE) != 0 && (a & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) == 0 && info(b).methods.contains(new Member("<clinit>", "()V"));
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(a, mn, md, s, e)) {
                    @Override public void visitCode() {
                        super.visitCode();
                        if (wake) { super.visitLdcInsn(Type.getObjectType(self)); super.visitMethodInsn(Opcodes.INVOKESTATIC, L, "ready", "(Ljava/lang/Class;)V", false); }
                    }
                    @Override public void visitLdcInsn(Object o) {
                        if (o instanceof String x && x.length() < 200 && x.indexOf('.') > 0) named(x.trim());
                        super.visitLdcInsn(o);
                    }
                    // Loading.forName and Legacy push one more value than the plugin did.
                    @Override public void visitMaxs(int st, int lo) { super.visitMaxs(st + 1, lo); }
                    @Override public void visitTypeInsn(int op, String t) {
                        String by = op == Opcodes.INSTANCEOF || op == Opcodes.CHECKCAST ? p.views.get(t) : null;
                        if (by != null && !self.equals(by)) super.visitMethodInsn(Opcodes.INVOKESTATIC, by, "view", "(Ljava/lang/Object;)L" + t + ";", false);
                        super.visitTypeInsn(op, op == Opcodes.NEW && t.equals("java/net/URLClassLoader") ? "nativehost/Loader" : t);
                    }
                    @Override public void visitFieldInsn(int op, String o, String n, String d) {
                        if (platform.containsKey(o) && !p.classes.containsKey(o)) {
                            if (!has(o, new Member(n, d), true)) {
                                String to = renames.getOrDefault(o, Map.of()).get(n);
                                if (to != null) n = to;
                                else if (o.equals("org/bukkit/Material") && n.startsWith("LEGACY_")) {}
                                else miss("field " + o + "." + n + " " + d, self);
                            }
                        } else absent(o, self, p);
                        super.visitFieldInsn(op, o, n, d);
                    }
                    @Override public void visitInvokeDynamicInsn(String n, String d, Handle h, Object... args) {
                        for (int i = 0; i < args.length; i++) if (args[i] instanceof Handle x) args[i] = fix(x);
                        super.visitInvokeDynamicInsn(n, d, fix(h), args);
                    }
                    private Handle fix(Handle x) {
                        String o = x.getOwner(), n = x.getName(), d = x.getDesc();
                        if (o.equals("java/lang/Class") && LOADING.contains(n + d) && x.getTag() == Opcodes.H_INVOKEVIRTUAL) return new Handle(Opcodes.H_INVOKESTATIC, L, n, "(Ljava/lang/Class;" + d.substring(1), false);
                        Info i = platform.get(o);
                        if (i == null || p.classes.containsKey(o) || i.itf == x.isInterface()) return x;
                        int tag = x.getTag();
                        if (tag == Opcodes.H_INVOKEVIRTUAL && i.itf) tag = Opcodes.H_INVOKEINTERFACE;
                        else if (tag == Opcodes.H_INVOKEINTERFACE && !i.itf) tag = Opcodes.H_INVOKEVIRTUAL;
                        return new Handle(tag, o, n, d, i.itf);
                    }
                    @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                        String key = n + d;
                        if (op == Opcodes.INVOKEVIRTUAL && o.equals("java/lang/Class") && LOADING.contains(key)) { super.visitMethodInsn(Opcodes.INVOKESTATIC, L, n, "(Ljava/lang/Class;" + d.substring(1), false); return; }
                        if (op == Opcodes.INVOKEVIRTUAL && o.equals("java/lang/invoke/MethodHandles$Lookup") && (n.equals("defineClass") || n.equals("defineHiddenClass"))) { super.visitMethodInsn(Opcodes.INVOKESTATIC, L, n, "(Ljava/lang/invoke/MethodHandles$Lookup;" + d.substring(1), false); return; }
                        if (n.equals("defineClass") && d.equals("(Ljava/lang/String;[BII)Ljava/lang/Class;") && op != Opcodes.INVOKESTATIC && !declares(p, o, n, d)) { super.visitMethodInsn(Opcodes.INVOKESTATIC, L, n, "(Ljava/lang/ClassLoader;" + d.substring(1), false); return; }
                        if (op == Opcodes.INVOKESTATIC && o.equals("java/lang/Class") && n.equals("forName")) {
                            if (d.equals("(Ljava/lang/String;)Ljava/lang/Class;") && (version & 0xffff) >= Opcodes.V1_5) {
                                super.visitLdcInsn(Type.getObjectType(self));
                                super.visitMethodInsn(op, L, n, "(Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Class;", false);
                                return;
                            }
                            if (d.startsWith("(Ljava/lang/String;ZL")) { super.visitMethodInsn(op, L, n, d, false); return; }
                        }
                        if (op == Opcodes.INVOKESTATIC && o.equals("java/lang/reflect/Proxy") && n.equals("newProxyInstance")) { super.visitMethodInsn(op, L, n, d, false); return; }
                        if (op == Opcodes.INVOKESTATIC && o.equals("java/lang/invoke/LambdaMetafactory") && n.equals("metafactory")) o = "nativehost/Lambdas";
                        if (op == Opcodes.INVOKESTATIC && o.equals("java/lang/invoke/MethodHandles") && n.equals("insertArguments")) o = "nativehost/Lambdas";
                        if (op == Opcodes.INVOKESTATIC && o.equals("java/util/ResourceBundle") && n.equals("getBundle") && !d.contains("Module")) {
                            if (!d.contains("ClassLoader")) { super.visitLdcInsn(Type.getObjectType(self)); d = d.replace(")", "Ljava/lang/Class;)"); }
                            super.visitMethodInsn(op, L, n, d, false);
                            return;
                        }
                        if (o.equals("java/net/URLClassLoader")) {
                            if (op == Opcodes.INVOKESPECIAL && n.equals("<init>")) o = "nativehost/Loader";
                            if (op == Opcodes.INVOKESTATIC && n.equals("newInstance")) { o = "nativehost/Loader"; }
                        }
                        if ((n.equals("valueOf") || n.equals("getByName") || n.equals("fromName")) && op == Opcodes.INVOKESTATIC && renames.containsKey(o) && d.startsWith("(Ljava/lang/String;)")) {
                            super.visitLdcInsn(o);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "nativehost/Legacy", "constant", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", false);
                        }
                        Info i = platform.get(o);
                        // Paper returns its own type of profile, plugins made for Spigot expect the parent type.
                        if (i != null && d.endsWith(PROFILE) && !p.classes.containsKey(o) && !has(o, new Member(n, d), false)) d = d.replace(PROFILE, PAPER_PROFILE);
                        if (i != null && !p.classes.containsKey(o)) {
                            if (!has(o, new Member(n, d), false) && !n.equals("<init>") || n.equals("<init>") && !i.methods.contains(new Member(n, d))) miss("method " + o + "." + n + d, self);
                            itf = i.itf;
                            if (itf && op == Opcodes.INVOKEVIRTUAL) op = Opcodes.INVOKEINTERFACE;
                            if (!itf && op == Opcodes.INVOKEINTERFACE) op = Opcodes.INVOKEVIRTUAL;
                        } else absent(o, self, p);
                        super.visitMethodInsn(op, o, n, d, itf);
                        int which = p.presents == null || !d.equals("()Ljava/lang/String;") || !o.equals("org/bukkit/Bukkit") && !o.equals("org/bukkit/Server") ? -1 : VERSIONS.indexOf(n);
                        if (p.presents != null && o.equals("io/papermc/paper/ServerBuildInfo") && n.equals("buildInfo")) {
                            super.visitInsn(Opcodes.POP); super.visitLdcInsn(p.presents[2]);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "nativehost/Legacy", "build", "(Ljava/lang/String;)Lio/papermc/paper/ServerBuildInfo;", false);
                        }
                        if (which >= 0) { super.visitInsn(Opcodes.POP); super.visitLdcInsn(which == 2 ? p.presents[p.presents.length - 1] + " (MC: " + p.presents[0] + ")" : p.presents[which]); }
                    }
                };
            }
        };
        r.accept(v, 0);
        return w.toByteArray();
    }
    static final String PROFILE = ")Lorg/bukkit/profile/PlayerProfile;", PAPER_PROFILE = ")Lcom/destroystokyo/paper/profile/PlayerProfile;";
    static final List<String> VERSIONS = List.of("getMinecraftVersion", "getBukkitVersion", "getVersion");
    static final Set<String> LOADING = Set.of("getClassLoader()Ljava/lang/ClassLoader;", "getResource(Ljava/lang/String;)Ljava/net/URL;", "getResourceAsStream(Ljava/lang/String;)Ljava/io/InputStream;", "getProtectionDomain()Ljava/security/ProtectionDomain;");

    static String pack(String n) { return n.substring(0, n.lastIndexOf('/') + 1); }
    static Set<String> uses(byte[] b) {
        Set<String> out = new HashSet<>();
        new ClassReader(b).accept(new ClassRemapper(new ClassWriter(0), new Remapper(Opcodes.ASM9) { @Override public String map(String n) { out.add(pack(n)); return n; } }), ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return out;
    }

    static boolean declares(Plugin p, String c, String n, String d) {
        for (byte[] b; (b = p.classes.get(c)) != null;) { Info i = info(b); if (i.methods.contains(new Member(n, d))) return true; c = i.parent; }
        return false;
    }
    /** Classes of the server and of the language that plugins look up by name. */
    static final Set<String> named = new TreeSet<>();
    static void named(String s) {
        String c = s.replace('.', '/');
        if (platform.containsKey(c) || s.matches("(javax?|jdk|sun)\\.[\\w.$]+") && ClassLoader.getSystemResource(c + ".class") != null) named.add(s);
    }
    static void miss(String what, String by) { missing.computeIfAbsent(what, k -> new TreeSet<>()).add(by); }
    static void absent(String o, String by, Plugin p) {
        if (o.startsWith("[") || o.startsWith("java/") || o.startsWith("javax/") || o.startsWith("jdk/") || o.startsWith("sun/") || o.startsWith("com/sun/") || o.startsWith("org/w3c/") || o.startsWith("org/xml/") || p.classes.containsKey(o)) return;
        miss("class " + o, by);
    }

    /** Our own sources in place of the part of a plugin that enters the original server. adapters/NAME/adapter.txt says for which jars.
     *  presents GAME API: this plugin refuses newer versions of the game although it works with them, and reads these ones instead.
     *  views TYPE CLASS: objects of the server cannot be of the plugin's TYPE; CLASS.view(object) gives it, or null, wherever the plugin asks. */
    record Adapter(Path dir) {
        void apply(Plugin p, String path, Path captured, StringBuilder properties, String[] inputs) throws IOException {
            List<String[]> rules = new ArrayList<>();
            for (String l : Files.readAllLines(dir.resolve("adapter.txt"))) if (!l.isBlank() && !l.startsWith("#")) rules.add(l.trim().split("\\s+", 2));
            String root = null;
            for (String[] r : rules) if (r[0].equals("root")) {
                String suffix = "/" + r[1];
                for (String name : p.classes.keySet()) if (name.endsWith(suffix)) {
                    if (root != null) throw new IOException(p.name + ": ambiguous adapter root " + r[1]);
                    root = name.substring(0, name.length() - suffix.length());
                }
                if (root == null) return;
                if (!root.matches("[a-zA-Z_$][a-zA-Z0-9_$]*(/[a-zA-Z_$][a-zA-Z0-9_$]*)*"))
                    throw new IOException(p.name + ": invalid adapter package");
                for (String[] rule : rules) if (Set.of("needs", "unless", "drop").contains(rule[0]))
                    rule[1] = rule[1].replaceAll("\\bROOT\\b", java.util.regex.Matcher.quoteReplacement(root));
            }
            for (String[] r : rules) if (r[0].equals("needs") && !p.classes.containsKey(r[1]) || r[0].equals("unless") && p.classes.containsKey(r[1])) return;
            for (String[] r : rules) if (r[0].equals("classpath")) {
                for (int i = 4; i < inputs.length; i++) try (ZipFile jar = new ZipFile(inputs[i])) {
                    if (jar.getEntry(r[1] + ".class") != null) {
                        path += ":" + inputs[i];
                        break;
                    }
                }
            }
            if (Files.isDirectory(captured)) try (var s = Files.walk(captured)) { for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".jar"))::iterator) path += ":" + f; }
            for (String[] r : rules) if (r[0].equals("presents")) p.presents = r[1].split("\\s+");
            for (String[] r : rules) if (r[0].equals("views")) { String[] v = r[1].split("\\s+"); p.views.put(v[0], v[1]); }
            try (var s = Files.walk(dir)) { if (s.noneMatch(x -> x.toString().endsWith(".java"))) return; }
            Path out = Files.createTempDirectory("adapter");
            try {
                List<String> args = new ArrayList<>(List.of("-nowarn", "-proc:none", "-implicit:none", "-Xlint:none", "-cp", path, "-d", out.toString()));
                try (var s = Files.walk(dir)) {
                    for (Path file : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".java"))::iterator) {
                        if (root != null) {
                            Path dest = out.resolve("src").resolve(dir.relativize(file));
                            Files.createDirectories(dest.getParent());
                            file = Files.writeString(dest, Files.readString(file).replaceAll("\\bROOT\\b",
                                java.util.regex.Matcher.quoteReplacement(root.replace('/', '.'))));
                        }
                        args.add(file.toString());
                    }
                }
                ByteArrayOutputStream err = new ByteArrayOutputStream();
                if (javax.tools.ToolProvider.getSystemJavaCompiler().run(null, err, err, args.toArray(String[]::new)) != 0) throw new IOException(p.name + ": adapter " + dir.getFileName() + " does not fit:\n" + err);
                for (String[] r : rules) {
                    if (r[0].equals("drop")) p.classes.keySet().removeIf(x -> x.startsWith(r[1]));
                    if (r[0].equals("property")) properties.append(r[1]).append('\n');
                }
                try (var s = Files.walk(out)) {
                    for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator)
                        p.classes.put(strip(out.relativize(f).toString()), Files.readAllBytes(f));
                }
            } finally {
                try (var s = Files.walk(out)) {
                    for (Path f : (Iterable<Path>) s.sorted(Comparator.reverseOrder())::iterator) Files.delete(f);
                }
            }
        }
    }

    /** A start-up method that fills a table of thousands of entries takes the compiler memory by the square of its calls: it becomes a row of short methods. */
    static byte[] split(byte[] b) {
        int[] calls = {0};
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                return !name.equals("<clinit>") ? null : new MethodVisitor(Opcodes.ASM9) { @Override public void visitMethodInsn(int op, String owner, String n, String d, boolean i) { calls[0]++; } };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        if (calls[0] < 1000) return b;
        ClassNode c = new ClassNode();
        new ClassReader(b).accept(c, ClassReader.EXPAND_FRAMES);
        if ((c.access & Opcodes.ACC_INTERFACE) != 0) return b; // its fields have to stay final
        MethodNode m = c.methods.stream().filter(x -> x.name.equals("<clinit>")).findFirst().orElseThrow();
        if (!m.tryCatchBlocks.isEmpty()) return b;
        AbstractInsnNode[] all = m.instructions.toArray();
        BitSet empty = new BitSet();
        AnalyzerAdapter stack = new AnalyzerAdapter(c.name, m.access, m.name, m.desc, null);
        for (int i = 0; i < all.length; i++) {
            empty.set(i, stack.stack != null && stack.stack.isEmpty());
            all[i].accept(stack);
        }
        // Nothing crosses a cut: no value on the stack, no jump, no variable used on both sides.
        BitSet crossed = new BitSet();
        Map<Integer, int[]> variables = new HashMap<>();
        for (int i = 0; i < all.length; i++) {
            int v = all[i] instanceof VarInsnNode x ? x.var : all[i] instanceof IincInsnNode x ? x.var : -1, at = i;
            if (v >= 0) variables.computeIfAbsent(v, k -> new int[]{at, at})[1] = i;
            if (all[i] instanceof TableSwitchInsnNode || all[i] instanceof LookupSwitchInsnNode || all[i].getOpcode() == Opcodes.RETURN && i < all.length - 3 && Arrays.stream(all, i + 1, all.length).anyMatch(x -> x.getOpcode() >= 0)) return b;
            if (all[i] instanceof JumpInsnNode j) { int to = m.instructions.indexOf(j.label); crossed.set(Math.min(i, to) + 1, Math.max(i, to) + 1); }
        }
        for (int[] r : variables.values()) crossed.set(r[0] + 1, r[1] + 1);
        List<Integer> cuts = new ArrayList<>(List.of(0));
        for (int i = 1, n = 0; i < all.length; i++) {
            if (n >= 200 && !crossed.get(i) && empty.get(i) && all[i].getOpcode() >= 0 && all[i].getOpcode() != Opcodes.RETURN) { cuts.add(i); n = 0; }
            if (all[i] instanceof MethodInsnNode) n++;
        }
        cuts.add(all.length);
        MethodNode start = new MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        for (int k = 0; k + 1 < cuts.size(); k++) {
            int from = cuts.get(k), to = cuts.get(k + 1);
            MethodNode part = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, "nativehost$start" + k, "()V", null, null);
            part.maxLocals = m.maxLocals; part.maxStack = m.maxStack;
            for (int i = from; i < to; i++) {
                AbstractInsnNode x = all[i];
                m.instructions.remove(x);
                if (x instanceof LineNumberNode) continue;
                if (x instanceof FrameNode f) {
                    // Variables of the other parts are not there.
                    List<Object> own = new ArrayList<>();
                    int slot = 0;
                    for (Object l : f.local) {
                        int[] r = variables.get(slot);
                        boolean wide = l == Opcodes.LONG || l == Opcodes.DOUBLE;
                        if (r != null && r[0] >= from && r[0] < i) own.add(l); else { own.add(Opcodes.TOP); if (wide) own.add(Opcodes.TOP); }
                        slot += wide ? 2 : 1;
                    }
                    f.local = own;
                }
                if (x instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTSTATIC && f.owner.equals(c.name)) for (FieldNode d : c.fields) if (d.name.equals(f.name) && d.desc.equals(f.desc)) d.access &= ~Opcodes.ACC_FINAL;
                part.instructions.add(x);
            }
            if (to < all.length) part.instructions.add(new InsnNode(Opcodes.RETURN));
            c.methods.add(part);
            start.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, c.name, part.name, "()V", false));
        }
        start.instructions.add(new InsnNode(Opcodes.RETURN));
        c.methods.set(c.methods.indexOf(m), start);
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.accept(w);
        return w.toByteArray();
    }

    /** What the declared libraries hold besides classes, without what is made for other machines. */
    static void files(Plugin p, Path captured) throws IOException {
        List<Path> jars = new ArrayList<>();
        if (Files.isDirectory(captured)) try (var s = Files.list(captured)) { s.filter(x -> x.getFileName().toString().matches("lib-.*\\.jar")).sorted().forEach(jars::add); }
        Set<String> names = new HashSet<>();
        ZipOutputStream out = null;
        for (Path jar : jars) try (ZipFile z = new ZipFile(jar.toFile())) {
            for (ZipEntry e : (Iterable<ZipEntry>) z.stream().map(x -> (ZipEntry) x)::iterator) {
                String n = e.getName(), l = n.toLowerCase(Locale.ROOT);
                if (e.isDirectory() || n.endsWith(".class") || n.startsWith("META-INF/services/") || n.startsWith("META-INF/maven/") || n.equals("META-INF/MANIFEST.MF") || l.matches("META-INF/.*\\.(sf|rsa|dsa)")) continue;
                if (l.matches(".*(osx|darwin|macos|windows|freebsd|aarch64|arm64|armv\\d|ppc64|s390x|riscv|musl).*") && l.matches(".*(\\.(so|dll|dylib|jnilib)|lib)[^/]*")) continue;
                if (!names.add(n)) continue;
                if (out == null) out = new ZipOutputStream(p.files);
                out.putNextEntry(new ZipEntry(n));
                try (InputStream in = z.getInputStream(e)) { in.transferTo(out); }
            }
        }
        if (out != null) out.close();
    }

    public static void main(String[] a) throws Exception {
        for (String s : a[0].split(":")) if (!s.isEmpty()) index(Path.of(s));
        for (String l : Files.readAllLines(Path.of(a[1]))) {
            if (l.isBlank() || l.startsWith("#")) continue;
            String[] w = l.trim().split("\\s+");
            Map<String, String> m = renames.computeIfAbsent(w[0], k -> new HashMap<>());
            for (int i = 1; i < w.length; i++) m.put(w[i].split("=")[0], w[i].split("=")[1]);
        }
        Path out = Path.of(a[2]), cap = Path.of(a[3]);
        Files.createDirectories(out);
        List<Adapter> adapters = new ArrayList<>();
        Path dir = Path.of(System.getProperty("adapters"));
        if (Files.isDirectory(dir)) try (var s = Files.list(dir)) { for (Path d : (Iterable<Path>) s.sorted()::iterator) if (Files.exists(d.resolve("adapter.txt"))) adapters.add(new Adapter(d)); }
        List<Plugin> all = new ArrayList<>();
        Map<String, byte[]> taken = new HashMap<>();
        Set<String> fullReflection = new HashSet<>();
        for (int i = 4; i < a.length; i++) {
            Plugin p = new Plugin();
            p.name = Path.of(a[i]).getFileName().toString();
            try (ZipFile z = new ZipFile(a[i])) {
                // The portable worker repacks archives. PluginLoading uses the original
                // byte length, while the descriptor CRC comes from validated bytes.
                File input = new File(a[i]);
                String originals = System.getProperty("nativehost.originals");
                File original = originals == null ? input : new File(originals, input.getName());
                if (!original.isFile()) throw new IOException("missing original archive");
                p.key = key(z, original);
            }
            add(p, new FileInputStream(a[i]));
            // The portable worker selects verified captures by full source SHA-256
            // and keeps each input separate even when descriptor CRC and size collide.
            Path input = Path.of(a[i]);
            Path c = System.getProperty("nativehost.originals") == null ? cap.resolve(p.key)
                : input.resolveSibling("captured").resolve(p.name.replaceFirst("[.]jar$", ""));
            files(p, c);
            Set<String> typeOnly = new HashSet<>();
            if (Files.isDirectory(c)) try (var s = Files.walk(c)) {
                for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile).sorted()::iterator) {
                    if (f.toString().endsWith("-types.jar") && System.getProperty("nativehost.originals") != null) {
                        // Only the trusted setup selects this mode. Keep named classes and
                        // statically reached members without rooting every method in the library.
                        Set<String> before = new HashSet<>(p.classes.keySet());
                        add(p, Files.newInputStream(f));
                        for (String name : p.classes.keySet()) if (!before.contains(name)) typeOnly.add(name);
                    } else if (f.toString().endsWith(".jar")) add(p, Files.newInputStream(f));
                    else if (f.toString().endsWith(".class")) made(p, Files.readAllBytes(f), strip(f.getFileName().toString()));
                }
            }
            LuckPermsEvents.prepare(p.classes);
            StringBuilder properties = new StringBuilder();
            for (Adapter x : adapters) x.apply(p, a[0] + ":" + a[i], c, properties, a);
            p.properties = properties.toString();
            // The original server looks in its own classes first.
            // A class written inside one of those has nobody left to use it.
            p.classes.keySet().removeIf(n -> platform.containsKey(n) || n.indexOf('$') > 0 && platform.containsKey(n.substring(0, n.indexOf('$'))));
            // Same names with other content: rename whole packages, and what refers to them among the shared ones.
            Set<String> packages = new HashSet<>();
            List<String> same = new ArrayList<>();
            for (var e : p.classes.entrySet()) {
                byte[] o = taken.get(e.getKey());
                if (o == null) continue;
                if (Arrays.equals(o, e.getValue())) same.add(e.getKey()); else packages.add(pack(e.getKey()));
            }
            if (!packages.isEmpty()) {
                Map<String, Set<String>> uses = new HashMap<>();
                for (String x : same) uses.put(x, uses(p.classes.get(x)));
                for (boolean more = true; more;) {
                    more = false;
                    for (String x : same) if (!packages.contains(pack(x)) && uses.get(x).stream().anyMatch(packages::contains)) more |= packages.add(pack(x));
                }
                for (String n : p.classes.keySet()) if (packages.contains(pack(n))) p.renamed.put(n, "p" + i + "/" + n);
            }
            for (var e : p.classes.entrySet()) if (!p.renamed.containsKey(e.getKey())) taken.put(e.getKey(), e.getValue());
            for (String name : p.classes.keySet()) if (!typeOnly.contains(name))
                fullReflection.add(p.renamed.getOrDefault(name, name));
            all.add(p);
        }
        // Who already wrote a class: identical copies are written once.
        Set<String> written = new HashSet<>(), instantiable = new HashSet<>(), views = new HashSet<>(), arrays = new TreeSet<>();
        // Packages with native methods: their C side looks up classes, fields and methods by name, there and below.
        Set<String> jni = new HashSet<>();
        int n = 0;
        for (Plugin p : all) {
            StringBuilder names = new StringBuilder();
            Set<String> told = new HashSet<>();
            boolean[] lists = {false};
            try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(out.resolve("p" + n++ + ".jar"))))) {
                z.setLevel(1);
                for (var e : p.classes.entrySet()) {
                    String c = p.renamed.getOrDefault(e.getKey(), e.getKey());
                    names.append(e.getKey().replace('/', '.')).append(c.equals(e.getKey()) ? "" : " " + c.replace('/', '.')).append('\n');
                    if (!written.add(c)) continue;
                    byte[] b;
                    try { b = split(rewrite(p, e.getValue())); } catch (RuntimeException x) { System.err.println(p.name + " " + c + ": " + x); continue; }
                    if ((new ClassReader(b).getAccess() & 0x600) == 0) instantiable.add(c);
                    // NBT-API makes the body of these interfaces, and calls their own methods.
                    if (Arrays.stream(new ClassReader(b).getInterfaces()).anyMatch(x -> x.endsWith("/wrapper/NBTProxy"))) views.add(c);
                    literals(b, told, lists);
                    if (!jni.contains(pack(c))) new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                        @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                            if ((access & Opcodes.ACC_NATIVE) != 0) jni.add(pack(c));
                            return null;
                        }
                    }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                    z.putNextEntry(new ZipEntry(c + ".class")); z.write(b);
                }
                for (var e : p.services.entrySet()) {
                    StringBuilder t = new StringBuilder();
                    for (String l : new String(e.getValue()).split("\\R")) { l = l.split("#", 2)[0].trim(); if (!l.isEmpty() && p.classes.containsKey(l.replace('.', '/'))) t.append(p.renamed.getOrDefault(l.replace('.', '/'), l).replace('/', '.')).append('\n'); }
                    String s = e.getKey().substring(18);
                    z.putNextEntry(new ZipEntry("META-INF/services/" + p.renamed.getOrDefault(s.replace('.', '/'), s).replace('/', '.'))); z.write(t.toString().getBytes());
                }
                for (var e : p.sums.entrySet()) { z.putNextEntry(new ZipEntry("nativehost-made/" + e.getKey())); z.write(p.renamed.getOrDefault(e.getValue(), e.getValue()).replace('/', '.').getBytes()); }
                if (p.files.size() > 0) { z.putNextEntry(new ZipEntry("nativehost-files/" + p.key)); z.write(p.files.toByteArray()); }
                if (!p.properties.isEmpty()) { z.putNextEntry(new ZipEntry("nativehost-properties/" + p.key)); z.write(p.properties.getBytes()); }
                // It makes lists of a class it is given: any it names may be the one.
                if (lists[0]) arrays.addAll(told);
                // Which plugin each class belongs to, read by nativehost.Loading.
                z.putNextEntry(new ZipEntry("nativehost-classes/" + p.key)); z.write(names.toString().getBytes());
                z.putNextEntry(new ZipEntry("nativehost-keys/" + (n - 1))); z.write(p.key.getBytes());
            }
        }
        StringBuilder t = new StringBuilder();
        missing.keySet().removeIf(k -> k.startsWith("class ") && written.contains(k.substring(6)));
        for (var e : missing.entrySet()) t.append(e.getKey()).append("  <- ").append(String.join(", ", e.getValue().stream().limit(4).toList())).append('\n');
        Files.writeString(out.resolve("missing.txt"), t);
        // Plugins find each other's and their own classes by name; the compiler must keep them all.
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out.resolve("reachability-metadata.json")))) {
            w.print("{\"reflection\":[");
            String sep = "";
            for (String c : written) {
                if (!fullReflection.contains(c)) {
                    w.print(sep + "\n{\"type\":\"" + c.replace('/', '.') + "\"}");
                    sep = ",";
                    continue;
                }
                w.print(sep + "\n{\"type\":\"" + c.replace('/', '.') + "\"" + (jni.stream().anyMatch(c::startsWith) ? ",\"jniAccessible\":true" : "") + ",\"allDeclaredConstructors\":true,\"allDeclaredMethods\":true,\"allDeclaredFields\":true,\"allPublicMethods\":true" + (instantiable.contains(c) ? ",\"unsafeAllocated\":true}" : "}"));
                sep = ",";
            }
            for (String c : views) w.print(",\n{\"type\":{\"proxy\":[\"" + c.replace('/', '.') + "\"]},\"methods\":[{\"name\":\"proxyClassLookup\",\"parameterTypes\":[\"java.lang.invoke.MethodHandles$Lookup\"]}]}");
            for (String c : arrays) { w.print(sep + "\n{\"type\":\"" + c.replace('/', '.') + "[]\"}"); sep = ","; }
            for (String c : named) {
                w.print(sep + "\n{\"type\":\"" + c + "\",\"allDeclaredConstructors\":true,\"allDeclaredMethods\":true,\"allDeclaredFields\":true,\"allPublicMethods\":true}");
                sep = ",";
            }
            w.print("],\"resources\":[{\"glob\":\"nativehost-classes/*\"},{\"glob\":\"nativehost-keys/*\"},{\"glob\":\"nativehost-made/*\"},{\"glob\":\"nativehost-files/*\"},{\"glob\":\"nativehost-properties/*\"}]}");
        }
    }
}
