package nativehost.adapters;

import com.sk89q.worldedit.blocks.BaseItem;
import com.sk89q.worldedit.blocks.BaseItemStack;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.adapter.BukkitImplAdapter;
import com.sk89q.worldedit.entity.BaseEntity;
import com.sk89q.worldedit.internal.wna.WorldNativeAccess;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.registry.state.BooleanProperty;
import com.sk89q.worldedit.registry.state.DirectionalProperty;
import com.sk89q.worldedit.registry.state.EnumProperty;
import com.sk89q.worldedit.registry.state.IntegerProperty;
import com.sk89q.worldedit.registry.state.Property;
import com.sk89q.worldedit.util.Direction;
import com.sk89q.worldedit.util.SideEffect;
import com.sk89q.worldedit.util.SideEffectSet;
import com.sk89q.worldedit.util.concurrency.LazyReference;
import com.sk89q.worldedit.util.formatting.text.Component;
import com.sk89q.worldedit.util.formatting.text.TranslatableComponent;
import com.sk89q.worldedit.world.DataFixer;
import com.sk89q.worldedit.world.biome.BiomeType;
import com.sk89q.worldedit.world.biome.BiomeTypes;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.world.block.BlockState;
import com.sk89q.worldedit.world.block.BlockStateHolder;
import com.sk89q.worldedit.world.block.BlockType;
import com.sk89q.worldedit.world.block.BlockTypes;
import com.sk89q.worldedit.world.item.ItemType;
import com.sk89q.worldedit.world.item.ItemTypes;
import com.sk89q.worldedit.world.registry.BlockMaterial;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import nativehost.Blocks;
import nativehost.Host;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.enginehub.linbus.stream.LinBinaryIO;
import org.enginehub.linbus.tree.LinCompoundTag;
import org.enginehub.linbus.tree.LinRootEntry;

/** Blocks, items and biomes of the server for WorldEdit. */
public final class WorldEdit implements BukkitImplAdapter {
    private static final Map<Integer, BlockState> STATES = new HashMap<>();
    private static final Map<BlockState, Integer> IDS = new HashMap<>();

    private static synchronized BlockState state(int id) { return STATES.computeIfAbsent(id, WorldEdit::make); }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState make(int id) {
        Blocks.Def d = Blocks.of(id);
        BlockType t = BlockTypes.get("minecraft:" + d.name);
        if (t == null) return BlockTypes.AIR.getDefaultState();
        BlockState s = t.getDefaultState();
        for (var e : d.values(id).entrySet()) {
            Property p = t.getProperty(e.getKey());
            s = s.with(p, p.getValueFor(e.getValue()));
        }
        IDS.put(s, id);
        return s;
    }
    private static synchronized int id(BlockState s) {
        Integer known = IDS.get(s);
        if (known != null) return known;
        Blocks.Def d = Blocks.of(s.getBlockType().id());
        if (d == null) return -1;
        Map<String, String> v = new HashMap<>();
        s.getStates().forEach((p, x) -> v.put(p.getName(), String.valueOf(x).toLowerCase(Locale.ROOT)));
        int id = Blocks.id(d, v);
        IDS.put(s, id);
        return id;
    }

    @Override public DataFixer getDataFixer() { return null; }
    @Override public BlockState getBlock(Location l) { return state(Blocks.at(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ())); }
    @Override public BaseBlock getFullBlock(Location l) {
        String w = l.getWorld().getName();
        int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ(), id = Blocks.at(w, x, y, z);
        BlockState s = state(id);
        if (!Blocks.of(id).entity()) return s.toBaseBlock();
        LinCompoundTag t = nbt((byte[]) Host.call("b.nbt", w, x, y, z));
        return t == null ? s.toBaseBlock() : s.toBaseBlock(t);
    }

    // The host leaves out the name of the outer tag, two bytes after the first one.
    private static LinCompoundTag nbt(byte[] b) {
        if (b == null || b.length < 2) return null;
        byte[] n = new byte[b.length + 2];
        n[0] = b[0];
        System.arraycopy(b, 1, n, 3, b.length - 1);
        try { return LinBinaryIO.readUsing(new DataInputStream(new ByteArrayInputStream(n)), LinRootEntry::readFrom).value(); } catch (IOException x) { return null; }
    }
    private static byte[] nbt(LinCompoundTag t) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try { LinBinaryIO.write(new DataOutputStream(o), new LinRootEntry("", t)); } catch (IOException x) { throw new IllegalStateException(x); }
        byte[] b = o.toByteArray(), n = new byte[b.length - 2];
        n[0] = b[0];
        System.arraycopy(b, 3, n, 1, n.length - 1);
        return n;
    }

    private record Pos(int x, int y, int z) {}
    private static final class Access implements WorldNativeAccess<Object, Integer, Pos> {
        private final String world;
        private boolean physics;
        Access(World w) { world = w.getName(); }
        @Override public <B extends BlockStateHolder<B>> boolean setBlock(BlockVector3 p, B block, SideEffectSet effects) {
            int x = p.x(), y = p.y(), z = p.z(), old = Blocks.at(world, x, y, z), id = id(block.toImmutableState());
            if (id < 0) return false;
            if (id != old) Blocks.set(world, x, y, z, id, effects.shouldApply(SideEffect.NEIGHBORS));
            LinCompoundTag t = block instanceof BaseBlock b ? b.getNbt() : null;
            if (t == null) return id != old;
            var n = t.toBuilder().putInt("x", x).putInt("y", y).putInt("z", z);
            if (!((BaseBlock) block).getNbtId().isBlank()) n.putString("id", ((BaseBlock) block).getNbtId());
            return updateTileEntity(new Pos(x, y, z), n.build());
        }
        @Override public void setCurrentSideEffectSet(SideEffectSet s) { physics = s.shouldApply(SideEffect.NEIGHBORS); }
        @Override public Object getChunk(int x, int z) { return this; }
        @Override public Integer toNative(BlockState s) { return id(s); }
        @Override public Integer getBlockState(Object c, Pos p) { return Blocks.at(world, p.x, p.y, p.z); }
        @Override public Integer setBlockState(Object c, Pos p, Integer id) {
            int old = Blocks.at(world, p.x, p.y, p.z);
            if (old == id) return null;
            Blocks.set(world, p.x, p.y, p.z, id, physics);
            return old;
        }
        @Override public Integer getValidBlockForPosition(Integer id, Pos p) { return id; }
        @Override public Pos getPosition(int x, int y, int z) { return new Pos(x, y, z); }
        @Override public void updateLightingForBlock(Pos p) {}
        @Override public boolean updateTileEntity(Pos p, LinCompoundTag t) { Host.call("b.setnbt", world, p.x, p.y, p.z, nbt(t)); return true; }
        @Override public void notifyBlockUpdate(Object c, Pos p, Integer a, Integer b) {}
        @Override public boolean isChunkTicking(Object c) { return true; }
        @Override public void markBlockChanged(Object c, Pos p) {}
        @Override public void notifyNeighbors(Pos p, Integer a, Integer b) {}
        @Override public void updateNeighbors(Pos p, Integer a, Integer b, int limit) {}
        @Override public void onBlockStateChange(Pos p, Integer a, Integer b) {}
    }
    @Override public WorldNativeAccess<?, ?, ?> createWorldNativeAccess(World w) { return new Access(w); }

    @Override public BaseEntity getEntity(Entity e) { return new BaseEntity(BukkitAdapter.adapt(e.getType())); }
    @Override public Entity createEntity(Location l, BaseEntity s) {
        EntityType t = Registry.ENTITY_TYPE.get(NamespacedKey.fromString(s.getType().id()));
        return t == null || !t.isSpawnable() ? null : l.getWorld().spawnEntity(l, t);
    }

    @Override public Component getRichBlockName(BlockType t) { return TranslatableComponent.of(BukkitAdapter.adapt(t).translationKey()); }
    @Override public Component getRichItemName(ItemType t) { return TranslatableComponent.of(BukkitAdapter.adapt(t).translationKey()); }
    @Override public Component getRichItemName(BaseItemStack s) { return getRichItemName(s.getType()); }

    @Override public BlockMaterial getBlockMaterial(BlockType t) { Blocks.Def d = Blocks.of(t.id()); return d == null ? null : new Properties(d); }
    private record Properties(Blocks.Def d) implements BlockMaterial {
        @Override public boolean isAir() { return d.air(); }
        @Override public boolean isFullCube() { return d.fullCube(); }
        @Override public boolean isOpaque() { return d.opaque(); }
        @Override public boolean isPowerSource() { return d.name.equals("redstone_block") || d.props.containsKey("power") || d.name.endsWith("_button") || d.name.equals("lever") || d.name.contains("redstone_torch"); }
        @Override public boolean isLiquid() { return d.liquid(); }
        @Override public boolean isSolid() { return d.solid(); }
        @Override public float getHardness() { return d.hardness; }
        @Override public float getResistance() { return d.resistance; }
        @Override public float getSlipperiness() { return d.slipperiness; }
        @Override public int getLightValue() { return d.light(d.normal); }
        @Override public boolean isFragileWhenPushed() { return d.piston.equals("Destroy"); }
        @Override public boolean isUnpushable() { return d.piston.equals("Block"); }
        @Override public boolean isTicksRandomly() { return d.randomTicks(); }
        @Override public boolean isMovementBlocker() { return d.solid(); }
        @Override public boolean isBurnable() { return d.burnable(); }
        @Override public boolean isToolRequired() { return d.toolRequired(); }
        @Override public boolean isReplacedDuringPlacement() { return d.replaceable(); }
        @Override public boolean isTranslucent() { return !d.opaque(); }
        @Override public boolean hasContainer() {
            String n = d.name;
            return n.endsWith("chest") && !n.equals("ender_chest") || n.endsWith("shulker_box") || n.endsWith("furnace") || n.endsWith("_shelf") || Set.of("barrel", "hopper", "dispenser", "dropper", "smoker", "brewing_stand", "crafter", "chiseled_bookshelf", "decorated_pot", "jukebox", "lectern", "campfire", "soul_campfire").contains(n);
        }
    }
    @Override public Map<String, ? extends Property<?>> getProperties(BlockType t) {
        Map<String, Property<?>> out = new TreeMap<>();
        Blocks.Def d = Blocks.of(t.id());
        if (d != null) d.props.forEach((k, v) -> out.put(k,
            v.getFirst().equals("true") ? new BooleanProperty(k, v.stream().map(Boolean::valueOf).toList())
            : Character.isDigit(v.getFirst().charAt(0)) ? new IntegerProperty(k, v.stream().map(Integer::valueOf).toList())
            : k.equals("facing") || k.equals("vertical_direction") ? new DirectionalProperty(k, v.stream().map(x -> Direction.valueOf(x.toUpperCase(Locale.ROOT))).toList())
            : new EnumProperty(k, v)));
        return out;
    }

    @Override public void sendFakeNBT(Player p, BlockVector3 pos, LinCompoundTag nbt) {}
    @Override public void sendFakeOP(Player p) {}
    @Override public boolean simulateItemUse(org.bukkit.World w, BlockVector3 p, BaseItem i, Direction f) { return false; }
    @Override public boolean canPlaceAt(World w, BlockVector3 p, BlockState s) {
        try { return w.getBlockAt(p.x(), p.y(), p.z()).canPlace(BukkitAdapter.adapt(s)); } catch (RuntimeException x) { return true; }
    }
    @Override public ItemStack adapt(BaseItemStack i) { Material m = BukkitAdapter.adapt(i.getType()); return m == null ? ItemStack.empty() : new ItemStack(m, i.getAmount()); }
    @Override public BaseItemStack adapt(ItemStack i) { return new BaseItemStack(ItemTypes.get(i.getType().getKey().toString()), i.getAmount()); }
    @Override public Set<SideEffect> getSupportedSideEffects() { return EnumSet.of(SideEffect.LIGHTING, SideEffect.NEIGHBORS, SideEffect.ENTITY_AI, SideEffect.VALIDATION); }
    @Override public OptionalInt getInternalBlockStateId(BlockData d) { int id = Blocks.id(d.getAsString()); return id < 0 ? OptionalInt.empty() : OptionalInt.of(id); }
    @Override public OptionalInt getInternalBlockStateId(BlockState s) { int id = id(s); return id < 0 ? OptionalInt.empty() : OptionalInt.of(id); }
    @Override public boolean clearContainerBlockContents(World w, BlockVector3 p) { return Blocks.of(Blocks.at(w.getName(), p.x(), p.y(), p.z())).entity(); }
    @Override public void initializeRegistries() {
        for (org.bukkit.block.Biome b : Registry.BIOME) {
            String k = b.getKey().toString();
            if (BiomeType.REGISTRY.get(k) == null) BiomeType.REGISTRY.register(k, new BiomeType(k));
        }
    }
    @Override public void setBiome(Location l, BiomeType b) {
        org.bukkit.block.Biome x = Registry.BIOME.get(NamespacedKey.fromString(b.id()));
        if (x != null) l.getWorld().setBiome(l, x);
    }
    @Override public BiomeType getBiome(Location l) { BiomeType b = BiomeTypes.get(l.getWorld().getBiome(l).getKey().toString()); return b == null ? BiomeTypes.PLAINS : b; }
}
