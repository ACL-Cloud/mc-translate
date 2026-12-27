package xyz.jpenilla.squaremap.common.render;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import squaremap.libraries.com.google.inject.*;
import xyz.jpenilla.squaremap.common.chunksnapshot.ChunkSnapshotProviderFactory;
import xyz.jpenilla.squaremap.common.coordinate.*;
import xyz.jpenilla.squaremap.common.render.scanning.ScanSettings;
import xyz.jpenilla.squaremap.common.server.ServerAccess;
import xyz.jpenilla.squaremap.common.world.MapWorldInternal;

@Singleton
public final class RenderFactory {
    private static final Pattern REGION=Pattern.compile("r[.](-?[0-9]+)[.](-?[0-9]+)[.](mca|linear)");
    private final ChunkSnapshotProviderFactory provider;
    private final ServerAccess access;
    @Inject public RenderFactory(ServerAccess access,ChunkSnapshotProviderFactory provider) {
        this.access=access;
        this.provider=provider;
    }

    private RenderJob start(MapWorldInternal w,ScanSettings settings,RenderPlan plan,RenderJob.Mode mode,RenderCheckpointStore store) {
        var config=w.config();
        var limits=switch(mode) {
            case BACKGROUND -> config.BACKGROUND_RENDER;
            case RADIUS -> config.RADIUS_RENDER;
            case FULL -> config.FULL_RENDER;
        };
        return new RenderJob(w,provider,access,mode,limits,settings,plan,store);
    }

    private static Path regionDirectory(org.bukkit.World world) {
        Path own=world.getWorldFolder().toPath();
        var key=world.getKey();
        var roots=new LinkedHashSet<Path>();
        roots.add(own);
        for (var candidate : org.bukkit.Bukkit.getWorlds())
            if (candidate.getKey().equals(org.bukkit.NamespacedKey.minecraft("overworld"))) roots.add(candidate.getWorldFolder().toPath());
        for (Path root : roots) {
            var dimensions=root.resolve("dimensions");
            var current=dimensions.resolve(key.getNamespace()).resolve(key.getKey()).normalize();
            if (current.startsWith(dimensions.normalize()) && Files.isDirectory(current)) return current.resolve("region");
        }
        String legacy=switch (key.toString()) {
            case "minecraft:the_nether" -> "DIM-1";
            case "minecraft:the_end" -> "DIM1";
            default -> null;
        };
        if (legacy!=null) for (Path root : roots) {
            var region=root.resolve(legacy).resolve("region");
            if (Files.isDirectory(region)) return region;
        }
        return own.resolve("region");
    }

    RenderJob createFullRender(MapWorldInternal w,RenderCheckpointStore store) throws InterruptedException {
        var settings=ScanSettings.capture(w);
        var world=w.serverLevel().getWorld();
        var regions=new LinkedHashSet<RegionCoordinate>();
        var spawn=world.getSpawnLocation();
        regions.add(new RegionCoordinate(spawn.getBlockX()>>9,spawn.getBlockZ()>>9));
        // The plugin can run without a mounted world directory.
        for (var c : world.getLoadedChunks()) regions.add(new RegionCoordinate(c.getX()>>5,c.getZ()>>5));
        Path dir=regionDirectory(world);
        if (Files.isDirectory(dir)) {
            try (var files=Files.newDirectoryStream(dir)) {
                for (Path file : files) {
                    if (Thread.interrupted()) throw new InterruptedException();
                    var match=REGION.matcher(file.getFileName().toString());
                    if (match.matches()) regions.add(new RegionCoordinate(Integer.parseInt(match.group(1)),Integer.parseInt(match.group(2))));
                }
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        regions.removeIf(r -> !settings.visibility().shouldRenderRegion(r));
        return start(w,settings,RenderPlan.regions(regions,settings.visibility()::shouldRenderChunk),RenderJob.Mode.FULL,store);
    }

    RenderJob createRadiusRender(MapWorldInternal w,BlockPos center,int radius,RenderCheckpointStore store) throws InterruptedException {
        var settings=ScanSettings.capture(w);
        Iterable<ChunkCoordinate> area=() -> SpiralIterator.chunk(center.getX()>>4,center.getZ()>>4,radius>>4);
        return start(w,settings,RenderPlan.chunks(area,settings.visibility()::shouldRenderChunk),RenderJob.Mode.RADIUS,store);
    }

    RenderJob createBackgroundRender(MapWorldInternal w) throws InterruptedException {
        var settings=ScanSettings.capture(w);
        var batch=new LinkedHashSet<ChunkCoordinate>();
        try {
            int limit=w.config().BACKGROUND_RENDER.maxChunksPerInterval;
            while (batch.size()<limit && w.hasModifiedChunks()) {
                if (Thread.interrupted()) throw new InterruptedException();
                batch.add(w.nextModifiedChunk());
            }
            return start(w,settings,RenderPlan.chunks(batch,settings.visibility()::shouldRenderChunk),RenderJob.Mode.BACKGROUND,null);
        } catch (InterruptedException | RuntimeException e) {
            batch.forEach(w::chunkModified);
            throw e;
        }
    }

    RenderJob resumeRender(MapWorldInternal w,RenderCheckpointStore.Checkpoint saved,RenderCheckpointStore store) {
        var settings=ScanSettings.capture(w);
        saved.plan().retain(settings.visibility()::shouldRenderChunk);
        return start(w,settings,saved.plan(),saved.mode(),store);
    }
}
