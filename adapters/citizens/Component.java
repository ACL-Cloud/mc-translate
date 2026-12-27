package clib.net.kyori.adventure.text;

public interface Component {
    net.kyori.adventure.text.Component value();
    static TextComponent text(String message) { return () -> net.kyori.adventure.text.Component.text(message); }
    static TranslatableComponent.Builder translatable() {
        return new TranslatableComponent.Builder() {
            private String key;
            public TranslatableComponent.Builder key(String key) { this.key = key; return this; }
            public Component build() {
                var value = net.kyori.adventure.text.Component.translatable(key);
                return () -> value;
            }
        };
    }
}
