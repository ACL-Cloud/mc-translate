package nativehost;

import com.fastasyncworldedit.core.extent.processor.lighting.*;
import com.fastasyncworldedit.core.nbt.FaweCompoundTag;
import com.fastasyncworldedit.core.queue.IChunkGet;
import com.sk89q.worldedit.blocks.*;
import com.sk89q.worldedit.bukkit.adapter.BukkitImplAdapter;
import com.sk89q.worldedit.entity.BaseEntity;
import com.sk89q.worldedit.internal.wna.WorldNativeAccess;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.registry.state.*;
import com.sk89q.worldedit.util.*;
import com.sk89q.worldedit.util.formatting.text.Component;
import com.sk89q.worldedit.util.formatting.text.TranslatableComponent;
import com.sk89q.worldedit.world.DataFixer;
import com.sk89q.worldedit.world.biome.*;
import com.sk89q.worldedit.world.block.*;
import com.sk89q.worldedit.world.item.*;
import com.sk89q.worldedit.world.registry.BlockMaterial;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.enginehub.linbus.tree.*;

public final class Fawe implements BukkitImplAdapter<LinTag<?>> {
    private final Map<Integer,BlockState> states = new ConcurrentHashMap<>();
    private final Map<Integer,Integer> ids = new ConcurrentHashMap<>();
    private final List<Blocks.Def> definitions = Blocks.sorted();

    BlockState state(int id) {
        return states.computeIfAbsent(id, key -> {
            try {
                var state = BlockState.get(Blocks.text(key));
                // FAWE installs the tile reader lazily on the first material lookup.
                state.getMaterial();
                return state;
            } catch (Exception e) { throw new IllegalArgumentException(Blocks.text(key), e); }
        });
    }
    int id(BlockState state) {
        return ids.computeIfAbsent(state.getOrdinal(), k -> {
            int id = Blocks.id(state.getAsString());
            if (id < 0) throw new IllegalArgumentException("Unknown state " + state);
            return id;
        });
    }
    @Override public OptionalInt getInternalBlockStateId(BlockState state) {
        int id = Blocks.id(state.getAsString());
        return id < 0 ? OptionalInt.empty() : OptionalInt.of(id);
    }
    @Override public Collection<String> getRegisteredDefaultBlockStates() {
        return definitions.stream().map(d -> Blocks.text(d.normal)).toList();
    }
    private static <T> List<T> mutable(List<String> values, java.util.function.Function<String,T> fn) {
        var result = new ArrayList<T>(values.size());
        for (String value : values) result.add(fn.apply(value));
        return result;
    }
    private static Property<?> property(String name, List<String> values) {
        if (values.contains("true") && values.contains("false")) return new BooleanProperty(name, mutable(values, Boolean::valueOf));
        if (values.getFirst().matches("-?[0-9]+")) return new IntegerProperty(name, mutable(values, Integer::parseInt));
        if (name.endsWith("facing") || name.equals("vertical_direction"))
            return new DirectionalProperty(name, mutable(values, s -> Direction.valueOf(s.toUpperCase(Locale.ROOT))));
        return new EnumProperty(name, new ArrayList<>(values));
    }
    @Override public Map<String,Property<?>> getProperties(BlockType type) {
        var result = new LinkedHashMap<String,Property<?>>();
        var def = Blocks.of(type.id());
        if (def != null) def.props.forEach((name, values) -> result.put(name, property(name, values)));
        return result;
    }
    @Override public Map<String,List<Property<?>>> getAllProperties() {
        var result = new HashMap<String,List<Property<?>>>();
        for (var def : definitions) def.props.forEach((name, values) -> {
            var list = result.computeIfAbsent(name, k -> new ArrayList<>());
            var p = property(name, values);
            if (list.stream().noneMatch(other -> other.getValues().equals(p.getValues()))) list.add(p);
        });
        return result;
    }
    @Override public BlockMaterial getMaterial(BlockType type) {
        var d = Blocks.of(type.id());
        return d == null ? null : new Surface(d, d.normal);
    }
    @Override public BlockMaterial getMaterial(BlockState state) {
        var d = Blocks.of(state.getBlockType().id());
        if (d == null) return null;
        int id = Blocks.id(state.getAsString());
        return new Surface(d, id < 0 ? d.normal : id);
    }
    private record Surface(Blocks.Def block, int state) implements BlockMaterial {
        public boolean isAir() { return block.air(); }
        public boolean isFullCube() { return block.fullCube(); }
        public boolean isOpaque() { return block.opaque(); }
        public boolean isPowerSource() { return block.props.containsKey("power") || block.props.containsKey("powered") || block.name.equals("redstone_block"); }
        public boolean isLiquid() { return block.liquid(); }
        public boolean isSolid() { return block.solid(); }
        public float getHardness() { return block.hardness; }
        public float getResistance() { return block.resistance; }
        public float getSlipperiness() { return block.slipperiness; }
        public int getLightValue() { return block.light(state); }
        public int getLightOpacity() { return block.opacity; }
        public int getMapColor() { return block.color; }
        public boolean isFragileWhenPushed() { return "Destroy".equals(block.piston); }
        public boolean isUnpushable() { return "Block".equals(block.piston); }
        public boolean isTicksRandomly() { return block.randomTicks(); }
        public boolean isMovementBlocker() { return isSolid(); }
        public boolean isBurnable() { return block.burnable(); }
        public boolean isToolRequired() { return block.toolRequired(); }
        public boolean isReplacedDuringPlacement() { return block.replaceable(); }
        public boolean isTranslucent() { return !isOpaque(); }
        public boolean isTile() { return block.entity(); }
        public boolean hasContainer() { return isTile(); }
        public FaweCompoundTag defaultTile() { return null; }
    }

    @Override public IChunkGet get(World w, int x, int z) { return new Sections(this, w, x, z); }
    @Override public RelighterFactory getRelighterFactory() { return (mode, world, queue) -> new ServerLight(); }
    /** The server lights what it is given; FAWE refuses its own empty relighter. */
    private static final class ServerLight implements Relighter {
        private final java.util.concurrent.locks.ReentrantLock lock = new java.util.concurrent.locks.ReentrantLock();
        public boolean addChunk(int x, int z, byte[] skip, int mask) { return false; }
        public void addLightUpdate(int x, int y, int z) {}
        public void fixLightingSafe(boolean sky) {}
        public void clear() {}
        public void removeLighting() {}
        public void fixBlockLighting() {}
        public void fixSkyLighting() {}
        public boolean isEmpty() { return true; }
        public java.util.concurrent.locks.ReentrantLock getLock() { return lock; }
        public boolean isFinished() { return true; }
        public void close() {}
    }
    @Override public BlockState getBlock(Location l) { return state(Blocks.at(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ())); }
    @Override public BaseBlock getFullBlock(Location l) {
        var state = getBlock(l);
        var tag = state.getMaterial().isTile() ? Access.read(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ()) : null;
        return tag == null ? state.toBaseBlock() : state.toBaseBlock(tag);
    }
    @Override public WorldNativeAccess<?,?,?> createWorldNativeAccess(World w) { return new Access(this, w.getName()); }
    @Override public LinTag<?> fromNativeLin(LinTag<?> tag) { return tag; }
    @Override public LinTag<?> toNativeLin(LinTag<?> tag) { return tag; }
    @Override public DataFixer getDataFixer() { return null; }
    @Override public BaseEntity getEntity(Entity entity) { return new BaseEntity(adapt(entity.getType())); }
    @Override public Entity createEntity(Location l, BaseEntity state) {
        var type = adapt(state.getType());
        return type.isSpawnable() ? l.getWorld().spawnEntity(l, type) : null;
    }
    @Override public Component getRichBlockName(BlockType type) { return TranslatableComponent.of(adapt(type).translationKey()); }
    @Override public Component getRichItemName(ItemType type) { return TranslatableComponent.of(adapt(type).translationKey()); }
    @Override public Component getRichItemName(BaseItemStack stack) { return getRichItemName(stack.getType()); }
    @Override public ItemStack adapt(BaseItemStack item) { return new ItemStack(adapt(item.getType()), item.getAmount()); }
    @Override public BaseItemStack adapt(ItemStack item) { return new BaseItemStack(asItemType(item.getType()), item.getAmount()); }
    @Override public void sendFakeNBT(Player player, BlockVector3 pos, TileEntityBlock block, LinCompoundTag tag) {}
    @Override public void sendFakeOP(Player player) {}
    @Override public boolean canPlaceAt(World world, BlockVector3 pos, BlockState state) { return world.getBlockAt(pos.x(), pos.y(), pos.z()).canPlace(adapt(state)); }
    @Override public Set<SideEffect> getSupportedSideEffects() { return EnumSet.of(SideEffect.NEIGHBORS, SideEffect.LIGHTING); }
    @Override public boolean clearContainerBlockContents(World world, BlockVector3 p) {
        String w = world.getName();
        var tile = Access.read(w, p.x(), p.y(), p.z());
        if (tile == null || !tile.value().containsKey("Items")) return false;
        Access.write(w, p.x(), p.y(), p.z(), tile.toBuilder().remove("Items").build());
        return true;
    }
    @Override public Iterable<NamespacedKey> getRegisteredBiomes() { return Registry.BIOME.stream().map(Biome::getKey).toList(); }
    @Override public int getInternalBiomeId(BiomeType type) { return type.getInternalId(); }
    @Override public Biome adapt(BiomeType type) { return Registry.BIOME.get(NamespacedKey.fromString(type.id())); }
    @Override public BiomeType adapt(Biome biome) { return BiomeTypes.get(biome.getKey().toString()); }
    @Override public BiomeType getBiome(Location l) { return adapt(l.getWorld().getBiome(l)); }
    @Override public void setBiome(Location l, BiomeType type) { l.getWorld().setBiome(l, adapt(type)); }
}
