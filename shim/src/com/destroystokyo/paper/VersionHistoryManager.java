package com.destroystokyo.paper;

/** Plugins look for this class to tell Paper from Spigot. */
public enum VersionHistoryManager {
    INSTANCE;

    public VersionData getVersionData() { return new VersionData(null, org.bukkit.Bukkit.getVersion()); }

    public record VersionData(String oldVersion, String currentVersion) {
        public String getOldVersion() { return oldVersion; }
        public String getCurrentVersion() { return currentVersion; }
    }
}
