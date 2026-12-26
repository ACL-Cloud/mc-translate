package net.minecraft.resources;

/** Name of a game thing: namespace and path. */
public record Identifier(String getNamespace, String getPath) {
    public static Identifier fromNamespaceAndPath(String n, String p) { return new Identifier(n, p); }
    public static Identifier withDefaultNamespace(String p) { return new Identifier("minecraft", p); }
    public static Identifier parse(String s) { int i = s.indexOf(':'); return i < 0 ? withDefaultNamespace(s) : new Identifier(i == 0 ? "minecraft" : s.substring(0, i), s.substring(i + 1)); }
    public static Identifier tryParse(String s) { return s.matches("([a-z0-9_.-]*:)?[a-z0-9_./-]+") ? parse(s) : null; }
    @Override public String toString() { return getNamespace + ":" + getPath; }
}
