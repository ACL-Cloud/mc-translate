package net.kyori.adventure.util;

/** In the text library until its version 5; plugins made for earlier ones still name it. */
public interface Buildable<R, B extends Buildable.Builder<R>> {
    static <R extends Buildable<R, B>, B extends Builder<R>> R configureAndBuild(B builder, java.util.function.Consumer<? super B> consumer) {
        if (consumer != null) consumer.accept(builder);
        return builder.build();
    }

    B toBuilder();

    interface Builder<R> extends net.kyori.adventure.builder.AbstractBuilder<R> {
        @Override R build();
    }
}
