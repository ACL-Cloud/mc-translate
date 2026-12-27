package ch.ethz.globis.phtree;

import java.util.Arrays;

public interface PhTree<T> {
    T put(long[] point, T value);
    void clear();
    PhRangeQuery<T> rangeQuery(double radius, long... center);

    static <T> PhTree<T> create(int dimensions) {
        var index = PhTreeF.<T>create(dimensions);
        return new PhTree<>() {
            private double[] coords(long[] p) { return Arrays.stream(p).asDoubleStream().toArray(); }
            public T put(long[] p, T value) { return index.put(coords(p), value); }
            public void clear() { index.clear(); }
            public PhRangeQuery<T> rangeQuery(double radius, long... center) {
                return new PhRangeQuery<>(index.rangeQuery(radius, coords(center)));
            }
        };
    }
}
