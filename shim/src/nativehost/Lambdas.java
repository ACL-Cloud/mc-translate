package nativehost;

import java.lang.invoke.*;
import java.lang.reflect.InvocationHandler;
import java.util.function.*;

/** Functions a plugin makes while running, over a method it found by name: a compiled program cannot make classes. */
public final class Lambdas {
    private static final MethodHandle MAKE;
    static {
        try {
            MAKE = MethodHandles.lookup().findStatic(Lambdas.class, "make", MethodType.methodType(Object.class, Class.class, String.class, MethodHandle.class, Object[].class));
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }

    private Lambdas() {}

    /** Same as LambdaMetafactory.metafactory. */
    public static CallSite metafactory(MethodHandles.Lookup lookup, String name, MethodType factory, MethodType erased, MethodHandle impl, MethodType exact) {
        MethodHandle h = MethodHandles.insertArguments(MAKE, 0, factory.returnType(), name, impl);
        return new ConstantCallSite(h.asCollector(Object[].class, factory.parameterCount()).asType(factory));
    }

    /** A function over `h`, for the library Lmbda (listeners of Floodgate), which writes one class per function. */
    public static Object of(Class<?> type, java.lang.reflect.Method method, MethodHandle h) { return make(type, method.getName(), h, new Object[0]); }

    /**
     * MethodHandles.insertArguments. Plugins write final static fields with Unsafe and give the class as the place of its fields,
     * which holds in the usual JVM only: a compiled program keeps them elsewhere, and writing into the class stops it.
     */
    public static MethodHandle insertArguments(MethodHandle h, int at, Object... values) {
        if (System.getProperty("org.graalvm.nativeimage.imagecode") != null && values.length >= 2 && values[0] instanceof Class<?> && values[1] instanceof Long
            && h.type().parameterCount() == at + 3 && h.type().parameterType(at) == Object.class && h.type().parameterType(at + 1) == long.class) {
            values = values.clone();
            values[0] = Statics.base(h.type().parameterType(at + 2).isPrimitive());
        }
        return MethodHandles.insertArguments(h, at, values);
    }

    private static final class Statics {
        static Object object = "";
        static int primitive = 1;
        @SuppressWarnings({"deprecation", "removal"})
        static Object base(boolean primitive) {
            try {
                var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                f.setAccessible(true);
                return ((sun.misc.Unsafe) f.get(null)).staticFieldBase(primitive ? Statics.class.getDeclaredField("primitive") : Statics.class.getDeclaredField("object"));
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
    }

    @SuppressWarnings("unused")
    private static Object make(Class<?> type, String name, MethodHandle impl, Object[] kept) {
        if (type == Function.class) return (Function<Object, Object>) a -> call(impl, kept, a);
        if (type == BiFunction.class) return (BiFunction<Object, Object, Object>) (a, b) -> call(impl, kept, a, b);
        if (type == Supplier.class) return (Supplier<Object>) () -> call(impl, kept);
        if (type == Consumer.class) return (Consumer<Object>) a -> call(impl, kept, a);
        if (type == BiConsumer.class) return (BiConsumer<Object, Object>) (a, b) -> call(impl, kept, a, b);
        if (type == Runnable.class) return (Runnable) () -> call(impl, kept);
        return java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            if (method.getName().equals(name)) return call(impl, kept, args == null ? new Object[0] : args);
            if (method.isDefault()) return InvocationHandler.invokeDefault(self, method, args);
            return switch (method.getName()) {
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                default -> type.getSimpleName();
            };
        });
    }

    private static Object call(MethodHandle impl, Object[] kept, Object... given) {
        Object[] all = new Object[kept.length + given.length];
        System.arraycopy(kept, 0, all, 0, kept.length);
        System.arraycopy(given, 0, all, kept.length, given.length);
        try { return impl.invokeWithArguments(all); }
        catch (Throwable t) { throw Lambdas.<RuntimeException>as(t); }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> T as(Throwable t) throws T { throw (T) t; }
}
