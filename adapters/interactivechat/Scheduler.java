package com.loohp.interactivechat.libs.com.loohp.platformscheduler;

import com.loohp.interactivechat.libs.com.loohp.platformscheduler.platform.PlatformScheduler;
import com.loohp.interactivechat.libs.com.loohp.platformscheduler.platform.bukkit.BukkitProvider;
import java.util.concurrent.*;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

public final class Scheduler {
    private static final PlatformScheduler API = new BukkitProvider().provide();

    public static PlatformScheduler getPlatform() { return API; }
    public static boolean isPrimaryThread() { return API.isPrimaryThread(); }
    public static boolean isGlobalTickThread() { return API.isGlobalTickThread(); }
    public static boolean isOwnedByCurrentRegion(Entity entity) { return API.isOwnedByCurrentRegion(entity); }
    public static boolean isOwnedByCurrentRegion(Location location) { return API.isOwnedByCurrentRegion(location); }
    public static boolean isOwnedByCurrentRegion(Chunk chunk) { return API.isOwnedByCurrentRegion(chunk); }
    public static boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ) { return API.isOwnedByCurrentRegion(world, chunkX, chunkZ); }
    public static boolean isOwnedByCurrentRegion(Location location, int squareRadiusChunks) { return API.isOwnedByCurrentRegion(location, squareRadiusChunks); }
    public static boolean isOwnedByCurrentRegion(Chunk chunk, int squareRadiusChunks) { return API.isOwnedByCurrentRegion(chunk, squareRadiusChunks); }
    public static boolean isOwnedByCurrentRegion(World world, int chunkX, int chunkZ, int squareRadiusChunks) { return API.isOwnedByCurrentRegion(world, chunkX, chunkZ, squareRadiusChunks); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task) { API.executeOrScheduleSync(plugin, task); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task, Entity entity) { API.executeOrScheduleSync(plugin, task, entity); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task, Runnable retired, Entity entity) { API.executeOrScheduleSync(plugin, task, retired, entity); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task, Location location) { API.executeOrScheduleSync(plugin, task, location); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task, Chunk chunk) { API.executeOrScheduleSync(plugin, task, chunk); }
    public static void executeOrScheduleSync(Plugin plugin, Runnable task, World world, int chunkX, int chunkZ) { API.executeOrScheduleSync(plugin, task, world, chunkX, chunkZ); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task, Entity entity) { return new ScheduledTask(API.runTask(plugin, task, entity)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, long delay, Entity entity) { return new ScheduledTask(API.runTaskLater(plugin, task, delay, entity)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period, Entity entity) { return new ScheduledTask(API.runTaskTimer(plugin, task, delay, period, entity)); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task, Runnable retired, Entity entity) { return new ScheduledTask(API.runTask(plugin, task, retired, entity)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, Runnable retired, long delay, Entity entity) { return new ScheduledTask(API.runTaskLater(plugin, task, retired, delay, entity)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, Runnable retired, long delay, long period, Entity entity) { return new ScheduledTask(API.runTaskTimer(plugin, task, retired, delay, period, entity)); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task, Location location) { return new ScheduledTask(API.runTask(plugin, task, location)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, long delay, Location location) { return new ScheduledTask(API.runTaskLater(plugin, task, delay, location)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period, Location location) { return new ScheduledTask(API.runTaskTimer(plugin, task, delay, period, location)); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task, Chunk chunk) { return new ScheduledTask(API.runTask(plugin, task, chunk)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, long delay, Chunk chunk) { return new ScheduledTask(API.runTaskLater(plugin, task, delay, chunk)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period, Chunk chunk) { return new ScheduledTask(API.runTaskTimer(plugin, task, delay, period, chunk)); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task, World world, int chunkX, int chunkZ) { return new ScheduledTask(API.runTask(plugin, task, world, chunkX, chunkZ)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, long delay, World world, int chunkX, int chunkZ) { return new ScheduledTask(API.runTaskLater(plugin, task, delay, world, chunkX, chunkZ)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period, World world, int chunkX, int chunkZ) { return new ScheduledTask(API.runTaskTimer(plugin, task, delay, period, world, chunkX, chunkZ)); }
    public static ScheduledTask runTask(Plugin plugin, Runnable task) { return new ScheduledTask(API.runTask(plugin, task)); }
    public static ScheduledTask runTaskLater(Plugin plugin, Runnable task, long delay) { return new ScheduledTask(API.runTaskLater(plugin, task, delay)); }
    public static ScheduledTask runTaskTimer(Plugin plugin, Runnable task, long delay, long period) { return new ScheduledTask(API.runTaskTimer(plugin, task, delay, period)); }
    public static ScheduledTask runTaskAsynchronously(Plugin plugin, Runnable task) { return new ScheduledTask(API.runTaskAsynchronously(plugin, task)); }
    public static ScheduledTask runTaskLaterAsynchronously(Plugin plugin, Runnable task, long delay) { return new ScheduledTask(API.runTaskLaterAsynchronously(plugin, task, delay)); }
    public static ScheduledTask runTaskTimerAsynchronously(Plugin plugin, Runnable task, long delay, long period) { return new ScheduledTask(API.runTaskTimerAsynchronously(plugin, task, delay, period)); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task, Entity entity) { return API.callSyncMethod(plugin, task, entity); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task, Callable<T> retired, Entity entity) { return API.callSyncMethod(plugin, task, retired, entity); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task, Location location) { return API.callSyncMethod(plugin, task, location); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task, Chunk chunk) { return API.callSyncMethod(plugin, task, chunk); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task, World world, int chunkX, int chunkZ) { return API.callSyncMethod(plugin, task, world, chunkX, chunkZ); }
    public static <T> Future<T> callSyncMethod(Plugin plugin, Callable<T> task) { return API.callSyncMethod(plugin, task); }
}
