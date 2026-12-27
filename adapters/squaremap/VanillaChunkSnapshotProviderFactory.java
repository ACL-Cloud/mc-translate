package xyz.jpenilla.squaremap.common.chunksnapshot;

import net.minecraft.server.level.ServerLevel;
import xyz.jpenilla.squaremap.paper.chunksnapshot.PaperChunkSnapshotProviderFactory;

public final class VanillaChunkSnapshotProviderFactory implements ChunkSnapshotProviderFactory {
    public ChunkSnapshotProvider createChunkSnapshotProvider(ServerLevel level) {
        return new PaperChunkSnapshotProviderFactory().createChunkSnapshotProvider(level);
    }
}
