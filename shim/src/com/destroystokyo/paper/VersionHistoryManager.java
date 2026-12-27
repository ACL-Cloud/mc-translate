package com.destroystokyo.paper;

/** Plugins look for this name to know which server they run on. Our own class: nothing comes from the original server. */
public enum VersionHistoryManager {
    INSTANCE;

    public VersionData getVersionData() { return new VersionData(); }

    public static final class VersionData {
        public String getOldVersion() { return null; }
        public String getCurrentVersion() { return org.bukkit.Bukkit.getVersion(); }
    }
}
