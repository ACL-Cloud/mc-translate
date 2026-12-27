package com.comphenix.protocol;

import com.comphenix.protocol.error.*;
import com.comphenix.protocol.metrics.Statistics;
import com.comphenix.protocol.scheduler.*;
import com.comphenix.protocol.utility.MinecraftVersion;
import org.bukkit.plugin.java.JavaPlugin;

public class ProtocolLib extends JavaPlugin {
    public static final ReportType REPORT_CANNOT_DELETE_CONFIG=new ReportType("Cannot delete configuration");
    public static final ReportType REPORT_PLUGIN_LOAD_ERROR=new ReportType("Load failed");
    public static final ReportType REPORT_CANNOT_LOAD_CONFIG=new ReportType("Cannot load configuration");
    public static final ReportType REPORT_PLUGIN_ENABLE_ERROR=new ReportType("Enable failed");
    public static final ReportType REPORT_METRICS_IO_ERROR=new ReportType("Metrics I/O error");
    public static final ReportType REPORT_METRICS_GENERIC_ERROR=new ReportType("Metrics failed");
    public static final ReportType REPORT_CANNOT_PARSE_MINECRAFT_VERSION=new ReportType("Invalid version");
    public static final ReportType REPORT_CANNOT_REGISTER_COMMAND=new ReportType("Command registration failed");
    public static final ReportType REPORT_CANNOT_CREATE_TIMEOUT_TASK=new ReportType("Timeout task failed");
    public static final ReportType REPORT_CANNOT_UPDATE_PLUGIN=new ReportType("Update failed");

    private NativeManager manager;
    private ProtocolConfig config;
    private ProtocolScheduler scheduler;
    public void onLoad() {
        MinecraftVersion.setCurrentVersion(new MinecraftVersion(26,4,1));
        config=new ProtocolConfig(this);
        scheduler=new DefaultScheduler(this);
        manager=new NativeManager();
        ProtocolLibrary.init(this,config,manager,scheduler,new BasicErrorReporter());
        ProtocolLibrary.disableUpdates();
    }
    public void onEnable() {
        manager.start();
        var commands=new PacketCommands(this,manager);
        for (String name:java.util.List.of("protocol","packet","filter")) {
            var command=getCommand(name);
            if (command!=null) command.setExecutor(commands);
        }
        getServer().getPluginManager().registerEvents(manager,this);
        getServer().getOnlinePlayers().forEach(manager::attach);
    }
    public void onDisable() { if (manager!=null) manager.close(); }
    public void reloadConfig() { super.reloadConfig(); if (config!=null) config.reloadConfig(); }
    public Statistics getStatistics() { return null; }
    public ProtocolConfig getProtocolConfig() { return config; }
    public ProtocolScheduler getScheduler() { return scheduler; }
}
