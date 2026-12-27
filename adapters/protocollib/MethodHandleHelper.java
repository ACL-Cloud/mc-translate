package com.comphenix.protocol.reflect.accessors;

import java.lang.reflect.*;

// Prep registers the adapter's fields for reflection, including package-private packet classes.
final class MethodHandleHelper {
    public static MethodAccessor getMethodAccessor(Method m) {
        m.trySetAccessible();
        return new MethodAccessor() {
            public Method getMethod() { return m; }
            public Object invoke(Object target,Object... args) {
                try { return m.invoke(target,args); }
                catch (ReflectiveOperationException e) { throw new IllegalStateException(m.toString(),e); }
            }
        };
    }
    public static ConstructorAccessor getConstructorAccessor(Constructor<?> c) {
        c.trySetAccessible();
        return new ConstructorAccessor() {
            public Constructor<?> getConstructor() { return c; }
            public Object invoke(Object... args) {
                try { return c.newInstance(args); }
                catch (ReflectiveOperationException e) { throw new IllegalStateException(c.toString(),e); }
            }
        };
    }
    public static FieldAccessor getFieldAccessor(Field f) {
        f.trySetAccessible();
        return new FieldAccessor() {
            public Field getField() { return f; }
            public Object get(Object target) {
                try { return f.get(target); }
                catch (IllegalAccessException e) { throw new IllegalStateException(f.toString(),e); }
            }
            public void set(Object target,Object value) {
                try { f.set(target,value); }
                catch (IllegalAccessException e) { throw new IllegalStateException(f.toString(),e); }
            }
        };
    }
}
