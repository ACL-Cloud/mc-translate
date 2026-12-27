package ROOT.reflect.accessor;

import java.lang.reflect.Field;
import sun.misc.Unsafe;

/** The same calls on the public class: the original reaches the internal one by method handles, which only a JVM can do. */
@SuppressWarnings({"removal", "deprecation"})
public final class UnsafeAccess {
    private static final Unsafe U;
    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            U = (Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }
    private UnsafeAccess() {}

    public static long objectFieldOffset(Field f) { return U.objectFieldOffset(f); }
    public static long staticFieldOffset(Field f) { return U.staticFieldOffset(f); }
    public static Object staticFieldBase(Field f) { return U.staticFieldBase(f); }
    public static int addressSize() { return U.addressSize(); }
    public static long arrayBaseOffset(Class<?> c) { return U.arrayBaseOffset(c); }
    public static int arrayIndexScale(Class<?> c) { return U.arrayIndexScale(c); }
    public static void copyMemory(long from, long to, long size) { U.copyMemory(from, to, size); }
    public static void setMemory(Object o, long at, long size, byte v) { U.setMemory(o, at, size, v); }
    public static Object allocateInstance(Class<?> c) {
        try { return U.allocateInstance(c); } catch (InstantiationException e) { throw new IllegalStateException(e); }
    }
    public static void ensureClassInitialized(Class<?> c) {
        try { Class.forName(c.getName(), true, c.getClassLoader()); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
    }
    public static boolean getBoolean(Object o, long at) { return U.getBoolean(o, at); }
    public static void putBoolean(Object o, long at, boolean v) { U.putBoolean(o, at, v); }
    public static byte getByte(Object o, long at) { return U.getByte(o, at); }
    public static void putByte(Object o, long at, byte v) { U.putByte(o, at, v); }
    public static char getChar(Object o, long at) { return U.getChar(o, at); }
    public static void putChar(Object o, long at, char v) { U.putChar(o, at, v); }
    public static double getDouble(Object o, long at) { return U.getDouble(o, at); }
    public static void putDouble(Object o, long at, double v) { U.putDouble(o, at, v); }
    public static float getFloat(Object o, long at) { return U.getFloat(o, at); }
    public static void putFloat(Object o, long at, float v) { U.putFloat(o, at, v); }
    public static int getInt(Object o, long at) { return U.getInt(o, at); }
    public static void putInt(Object o, long at, int v) { U.putInt(o, at, v); }
    public static long getLong(Object o, long at) { return U.getLong(o, at); }
    public static void putLong(Object o, long at, long v) { U.putLong(o, at, v); }
    public static short getShort(Object o, long at) { return U.getShort(o, at); }
    public static void putShort(Object o, long at, short v) { U.putShort(o, at, v); }
    public static Object getObject(Object o, long at) { return U.getObject(o, at); }
    public static void putObject(Object o, long at, Object v) { U.putObject(o, at, v); }
}
