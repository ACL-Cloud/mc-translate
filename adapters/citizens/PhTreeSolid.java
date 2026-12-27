package ch.ethz.globis.phtree;

import java.util.*;

public final class PhTreeSolid<T> {
    private record Bounds(long[] min, long[] max) implements Comparable<Bounds> {
        public int compareTo(Bounds other) {
            int order = Arrays.compare(min, other.min);
            return order == 0 ? Arrays.compare(max, other.max) : order;
        }
        boolean matches(long[] from, long[] to, boolean entirely) {
            for (int i = 0; i < min.length; i++) {
                if (entirely ? min[i] < from[i] || max[i] > to[i] : max[i] < from[i] || min[i] > to[i]) return false;
            }
            return true;
        }
    }
    private final Map<Bounds,T> entries = new TreeMap<>();
    public static <T> PhTreeSolid<T> create(int dimensions) { return new PhTreeSolid<>(); }
    public T put(long[] min, long[] max, T value) { return entries.put(new Bounds(min.clone(), max.clone()), value); }
    public PhQueryS<T> queryInclude(long[] min, long[] max) { return query(min, max, true); }
    public PhQueryS<T> queryIntersect(long[] min, long[] max) { return query(min, max, false); }
    private PhQueryS<T> query(long[] min, long[] max, boolean entirely) {
        return new PhQueryS<>(entries.entrySet().stream().filter(e -> e.getKey().matches(min, max, entirely))
            .map(Map.Entry::getValue).iterator());
    }
    public static final class PhQueryS<T> extends PhTreeF.PhQueryF<T> {
        PhQueryS(Iterator<T> values) { super(values); }
    }
}
