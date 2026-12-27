package ch.ethz.globis.phtree;

import java.util.*;
import java.util.function.Predicate;

public final class PhTreeF<T> {
    private final Map<double[],T> points = new TreeMap<>(Arrays::compare);

    public static <T> PhTreeF<T> create(int dimensions) { return new PhTreeF<>(); }
    public void clear() { points.clear(); }
    public T put(double[] point, T value) { return points.put(point.clone(), value); }

    private Iterator<T> matching(Predicate<double[]> test) {
        return points.entrySet().stream().filter(e -> test.test(e.getKey())).map(Map.Entry::getValue).iterator();
    }
    public PhQueryF<T> query(double[] min, double[] max) {
        return new PhQueryF<>(matching(p -> {
            for (int i = 0; i < p.length; i++) if (p[i] < min[i] || p[i] > max[i]) return false;
            return true;
        }));
    }
    public PhRangeQueryF<T> rangeQuery(double radius, double... center) {
        return new PhRangeQueryF<>(matching(p -> {
            double sum = 0;
            for (int i = 0; i < p.length; i++) {
                double d = p[i] - center[i];
                sum += d*d;
            }
            return sum <= radius*radius;
        }));
    }
    public static class PhQueryF<T> implements Iterator<T> {
        private final Iterator<T> values;
        PhQueryF(Iterator<T> values) { this.values = values; }
        public boolean hasNext() { return values.hasNext(); }
        public T next() { return values.next(); }
        public T nextValue() { return next(); }
    }
    public static final class PhRangeQueryF<T> extends PhQueryF<T> {
        PhRangeQueryF(Iterator<T> values) { super(values); }
    }
}
