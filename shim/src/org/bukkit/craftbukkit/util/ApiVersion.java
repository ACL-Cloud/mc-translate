package org.bukkit.craftbukkit.util;

/** Version of the API the server offers. */
public record ApiVersion(int major, int minor, int patch) {
    public static final ApiVersion CURRENT = of(org.bukkit.Bukkit.getMinecraftVersion());
    public static ApiVersion of(String s) {
        String[] p = s.split("\\.");
        return new ApiVersion(Integer.parseInt(p[0]), p.length > 1 ? Integer.parseInt(p[1]) : 0, p.length > 2 ? Integer.parseInt(p[2]) : 0);
    }
    public String getVersionString() { return major + "." + minor + "." + patch; }
}
