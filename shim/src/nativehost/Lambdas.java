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
