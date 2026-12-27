package nativehost;

import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.internal.wna.WorldNativeAccess;
import com.sk89q.worldedit.world.block.BlockStateHolder;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.world.block.BlockState;
import java.io.*;
import org.enginehub.linbus.stream.LinBinaryIO;
import org.enginehub.linbus.tree.*;

final class Access implements WorldNativeAccess<String, BlockState, BlockVector3> {
    private final Fawe adapter;
    private final String world;
    private final ThreadLocal<Boolean> physics = ThreadLocal.withInitial(() -> false);

    Access(Fawe adapter, String world) { this.adapter = adapter; this.world = world; }

    static LinCompoundTag read(String world, int x, int y, int z) {
        byte[] bytes = (byte[]) Host.call("b.nbt", world, x, y, z);
        if (bytes == null || bytes.length == 0) return null;
        try {
            var input = new SequenceInputStream(new ByteArrayInputStream(new byte[]{bytes[0], 0, 0}),
                new ByteArrayInputStream(bytes, 1, bytes.length - 1));
            return LinBinaryIO.readUsing(new DataInputStream(input), LinRootEntry::readFrom).value();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static void write(String world, int x, int y, int z, LinCompoundTag tag) {
        var out = new ByteArrayOutputStream();
        var tile = tag.toBuilder().putInt("x", x).putInt("y", y).putInt("z", z).build();
        try { LinBinaryIO.write(new DataOutputStream(out), new LinRootEntry("", tile)); }
        catch (IOException e) { throw new UncheckedIOException(e); }
        byte[] data = out.toByteArray();
        // Network NBT has no root name.
        data[2] = data[0];
        Host.call("b.setnbt", world, x, y, z, java.util.Arrays.copyOfRange(data, 2, data.length));
    }

    @Override public <B extends BlockStateHolder<B>> boolean setBlock(BlockVector3 pos, B block, SideEffectSet effects) throws WorldEditException {
        var gate = Sections.gate(world, pos.x() >> 4, pos.z() >> 4);
        synchronized (gate) {
            try { return WorldNativeAccess.super.setBlock(pos, block, effects); }
            finally { gate.generation++; }
        }
    }
    public String getChunk(int x, int z) { return world; }
    public BlockState toNative(BlockState state) { return state; }
    public BlockVector3 getPosition(int x, int y, int z) { return BlockVector3.at(x, y, z); }
    public BlockState getBlockState(String w, BlockVector3 p) { return adapter.state(Blocks.at(w, p.x(), p.y(), p.z())); }
    public BlockState getValidBlockForPosition(BlockState state, BlockVector3 p) { return state; }
    public void setCurrentSideEffectSet(SideEffectSet effects) { physics.set(effects.shouldApply(SideEffect.NEIGHBORS)); }
    public BlockState setBlockState(String w, BlockVector3 p, BlockState state) {
        var before = getBlockState(w, p);
        if (before == state) return null;
        Blocks.set(w, p.x(), p.y(), p.z(), adapter.id(state), physics.get());
        return before;
    }
    public boolean updateTileEntity(BlockVector3 p, LinCompoundTag tag) {
        write(world, p.x(), p.y(), p.z(), tag);
        return true;
    }
    public boolean isChunkTicking(String w) { return true; }
    public void updateLightingForBlock(BlockVector3 p) {}
    public void markBlockChanged(String w, BlockVector3 p) {}
    public void notifyBlockUpdate(String w, BlockVector3 p, BlockState a, BlockState b) {}
    public void notifyNeighbors(BlockVector3 p, BlockState a, BlockState b) {}
    public void updateBlock(BlockVector3 p, BlockState a, BlockState b) {}
    public void updateNeighbors(BlockVector3 p, BlockState a, BlockState b, int limit) {}
    public void onBlockStateChange(BlockVector3 p, BlockState a, BlockState b) {}
    public void flush() { physics.remove(); }
}
