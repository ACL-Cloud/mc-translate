package com.nisovin.shopkeepers.compat.v26_4_R1_paper;

public final class CompatProviderImpl extends com.nisovin.shopkeepers.compat.v26_4_R1.CompatProviderImpl {
    public static final String VERSION_ID = "26_4_R1_paper";
    @Override public String getVersionId() { return VERSION_ID; }
    @Override public boolean isHandlePigZapEvent() { return false; }
    public Class<?> getCraftMagicNumbersClass() { return org.bukkit.Bukkit.getUnsafe().getClass(); }
}
