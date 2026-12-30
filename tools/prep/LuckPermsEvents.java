import java.security.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.GeneratorAdapter;
import org.objectweb.asm.commons.Method;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Compile the 5.5.95 event factory without loading plugin code in Prep. */
final class LuckPermsEvents {
    static final String ROOT = "me/lucko/luckperms/common/event/";
    static final String FACTORY = ROOT + "gen/GeneratedEventClass";
    static final String BASE = ROOT + "gen/AbstractEvent";
    static final String API = "Lnet/luckperms/api/LuckPerms;";
    static final String ARGS = "(" + API + "[Ljava/lang/Object;)";
    static final Type CLASS = Type.getType(Class.class), SELF = Type.getObjectType(FACTORY);

    static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    static void prepare(Map<String, byte[]> classes) throws GeneralSecurityException {
        byte[] raw = classes.get(FACTORY);
        if (raw == null || !classes.containsKey(ROOT + "EventDispatcher")) return;
        // Only replace the audited factory. Keep its LoadingMap, generate and preGenerate.
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
        if (!hash.equals("cbf496917d5d6ed74f8c9e30ca6b4051a73f077c5584be3e2a5c4a7a7771ed7b")) return;
        ClassNode factory = read(raw);
        factory.fields.removeIf(f -> !f.name.equals("CACHE"));
        factory.methods.removeIf(m -> m.name.equals("<init>") || m.name.equals("newInstance") || m.name.startsWith("lambda$new$"));
        factory.innerClasses.clear();
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        factory.accept(new ClassVisitor(ASM9, writer) {
            @Override public void visitEnd() {} // Append the replacement methods first.
        });
        writer.visitField(ACC_PRIVATE | ACC_FINAL, "type", "Ljava/lang/Class;", null, null).visitEnd();
        var init = method(writer, ACC_PRIVATE, "<init>", "(Ljava/lang/Class;)V");
        init.loadThis();
        init.invokeConstructor(Type.getType(Object.class), new Method("<init>", "()V"));
        init.loadThis();
        init.loadArg(0);
        init.putField(SELF, "type", CLASS);
        init.returnValue();
        init.endMethod();

        var create = method(writer, ACC_PUBLIC | ACC_VARARGS, "newInstance", ARGS + "Lnet/luckperms/api/event/LuckPermsEvent;");
        ClassNode dispatcher = read(classes.get(ROOT + "EventDispatcher"));
        MethodNode known = dispatcher.methods.stream().filter(m -> m.name.equals("getKnownEventTypes")).findFirst().orElseThrow();
        for (var insn : known.instructions) {
            if (!(insn instanceof LdcInsnNode ldc && ldc.cst instanceof Type event)) continue;
            Type impl = Type.getObjectType(ROOT + "gen/Prepared$" + event.getClassName().replace('.', '$'));
            Map<Integer, MethodNode> params = new TreeMap<>();
            collect(classes, event.getInternalName(), params, new HashSet<>());
            classes.put(impl.getInternalName(), implementation(event, impl, params.values()));
            Label next = create.newLabel();
            create.loadThis();
            create.getField(SELF, "type", CLASS);
            create.push(event);
            create.ifCmp(CLASS, GeneratorAdapter.NE, next);
            create.loadArg(1);
            create.arrayLength();
            create.push(params.size());
            create.ifICmp(GeneratorAdapter.NE, next);
            create.newInstance(impl);
            create.dup();
            create.loadArgs();
            create.invokeConstructor(impl, new Method("<init>", ARGS + "V"));
            create.returnValue();
            create.mark(next);
        }
        create.throwException(Type.getType(IllegalStateException.class), "Unknown event or wrong parameter count");
        create.endMethod();
        writer.visitEnd();
        classes.put(FACTORY, writer.toByteArray());
    }

    // LuckPerms sorts inherited getters by @Param value (including negative indices).
    static void collect(Map<String, byte[]> classes, String name, Map<Integer, MethodNode> params, Set<String> seen) {
        if (!seen.add(name)) return;
        ClassNode node = read(classes.get(name));
        for (String parent : node.interfaces) collect(classes, parent, params, seen);
        for (var m : node.methods) if (m.visibleAnnotations != null)
            for (var a : m.visibleAnnotations) if (a.desc.equals("Lnet/luckperms/api/event/util/Param;"))
                params.put((Integer) a.values.get(1), m);
    }

    static GeneratorAdapter method(ClassWriter w, int access, String name, String desc) {
        var g = new GeneratorAdapter(access, new Method(name, desc), null, null, w);
        g.visitCode();
        return g;
    }

    static byte[] implementation(Type event, Type impl, Collection<MethodNode> params) {
        ClassWriter w = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        w.visit(V1_8, ACC_PUBLIC | ACC_FINAL | ACC_SUPER, impl.getInternalName(), null, BASE, new String[]{event.getInternalName()});
        var init = method(w, ACC_PUBLIC, "<init>", ARGS + "V");
        init.loadThis();
        init.loadArg(0);
        init.invokeConstructor(Type.getObjectType(BASE), new Method("<init>", "(" + API + ")V"));
        int i = 0;
        for (var param : params) {
            Type type = Type.getReturnType(param.desc);
            w.visitField(ACC_PRIVATE | ACC_FINAL, param.name, type.getDescriptor(), null, null).visitEnd();
            init.loadThis();
            init.loadArg(1);
            init.push(i++);
            init.arrayLoad(Type.getType(Object.class));
            init.unbox(type);
            init.putField(impl, param.name, type);
            var getter = method(w, ACC_PUBLIC, param.name, param.desc);
            getter.loadThis();
            getter.getField(impl, param.name, type);
            getter.returnValue();
            getter.endMethod();
        }
        init.returnValue();
        init.endMethod();
        var type = method(w, ACC_PUBLIC, "getEventType", "()Ljava/lang/Class;");
        type.push(event);
        type.returnValue();
        type.endMethod();
        w.visitEnd();
        return w.toByteArray();
    }
}
