package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import kr.toxicity.model.api.bone.RenderedBone;
import kr.toxicity.model.api.bukkit.platform.*;
import kr.toxicity.model.api.data.blueprint.ModelBoundingBox;
import kr.toxicity.model.api.entity.*;
import kr.toxicity.model.api.mount.MountController;
import kr.toxicity.model.api.nms.*;
import kr.toxicity.model.api.platform.*;
import kr.toxicity.model.api.profile.ModelProfile;
import kr.toxicity.model.api.tracker.*;
import kr.toxicity.model.api.util.TransformedItemStack;
import nativehost.Packets;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

public final class NMSImpl implements NMS {
    public NMSVersion version() { return NMSVersion.V26_R4; }
    public boolean isProxyOnlineMode() { return Bukkit.getOnlineMode(); }
    public BaseEntity adapt(PlatformEntity entity) {
        return entity instanceof PlatformPlayer p ? adapt(p) : new BaseEntityImpl(entity);
    }
    public BasePlayer adapt(PlatformPlayer player) { return new BasePlayerImpl(player); }
    public ModelProfile profile(PlatformPlayer player) { return adapt(player).profile(); }
    public PacketBundler createBundler(int capacity) { return new PacketBundlerImpl(capacity); }
    public ModAnimationBundler createModAnimationBuilder(int capacity) { return player -> {}; }
    public ModelDisplay create(PlatformLocation location,double offset,Consumer<ModelDisplay> init) {
        var display = new ModelDisplayImpl(location,offset);
        init.accept(display);
        return display;
    }
    public ModelNametag createNametag(RenderedBone bone) { return new ModelNametagImpl(); }
    public HitBox createHitBox(BaseEntity base,RenderedBone bone,ModelBoundingBox box,MountController mount,HitBoxListener listener) {
        return new HitBoxImpl(base,bone,box,mount,listener);
    }
    public PlatformItemStack tint(PlatformItemStack input,int rgb) {
        var item = ((BukkitItemStack)input).source().clone();
        var meta = item.getItemMeta();
        if (meta!=null) {
            var color = Color.fromRGB(rgb & 0xffffff);
            if (meta instanceof LeatherArmorMeta leather) leather.setColor(color);
            var custom = meta.getCustomModelDataComponent();
            var colors = new ArrayList<>(custom.getColors());
            if (colors.isEmpty()) colors.add(color); else colors.set(0,color);
            custom.setColors(colors);
            meta.setCustomModelDataComponent(custom);
            item.setItemMeta(meta);
        }
        return new BukkitItemStack(item);
    }
    public PlatformItemStack rangeDispatch(PlatformItemStack input,List<Float> floats) {
        ItemStack item = ((BukkitItemStack)input).source().clone();
        var meta = item.getItemMeta();
        if (meta!=null) {
            var custom = meta.getCustomModelDataComponent();
            custom.setFloats(floats);
            meta.setCustomModelDataComponent(custom);
            item.setItemMeta(meta);
        }
        return new BukkitItemStack(item);
    }
    public TransformedItemStack createSkinItem(String model,List<Float> floats,List<Boolean> flags,List<String> strings,List<Integer> colors) {
        var item = new ItemStack(Material.PLAYER_HEAD);
        var meta = item.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(model));
        var custom = meta.getCustomModelDataComponent();
        custom.setFloats(floats); custom.setFlags(flags); custom.setStrings(strings);
        custom.setColors(colors.stream().map(Color::fromARGB).toList());
        meta.setCustomModelDataComponent(custom);
        item.setItemMeta(meta);
        return TransformedItemStack.of(new BukkitItemStack(item));
    }
    public void mount(EntityTrackerRegistry registry,PacketBundler packets) {
        var base = registry.entity();
        var entity = ((BukkitEntity)base.platform()).source();
        int[] riders = IntStream.concat(entity.getPassengers().stream().mapToInt(Entity::getEntityId),
            registry.displays().mapToInt(ModelDisplay::id)).distinct().toArray();
        PacketBundlerImpl.add(packets,Packets.passengers(base.id(),riders));
    }
    public PlayerChannelHandlerImpl inject(PlatformPlayer player) { return new PlayerChannelHandlerImpl(player); }
    public void hide(PlayerChannelHandler channel,EntityTrackerRegistry registry) {
        if (channel instanceof PlayerChannelHandlerImpl handler) handler.tracked.add(registry.entity().id());
        visibility(channel,registry,registry.hideOption(channel.uuid()));
    }
    private void visibility(PlayerChannelHandler channel,EntityTrackerRegistry registry,EntityHideOption options) {
        var base = registry.entity();
        Entity entity = ((BukkitEntity)base.platform()).source();
        Player p = ((BukkitPlayer)channel.player()).source();
        int flags = (!options.fire() && entity.getFireTicks()>0 ? 1 : 0) | (entity instanceof Player sneaking && sneaking.isSneaking() ? 2 : 0)
            | (entity instanceof Player sprinting && sprinting.isSprinting() ? 8 : 0) | (entity instanceof LivingEntity swimming && swimming.isSwimming() ? 16 : 0)
            | (options.visibility() || base.invisible() ? 32 : 0) | (!options.glowing() && base.glow() ? 64 : 0);
        List<byte[]> batch = new ArrayList<>();
        batch.add(new Packets.Meta(base.id()).bits(0,flags).build());
        if (entity instanceof LivingEntity living && living.getEquipment()!=null) {
            var eq = living.getEquipment();
            var items = new TreeMap<Integer,ItemStack>();
            if (options.equipment()) for (int i=0;i<6;i++) items.put(i,null);
            else {
                items.put(0,eq.getItemInMainHand()); items.put(1,eq.getItemInOffHand());
                items.put(2,eq.getBoots()); items.put(3,eq.getLeggings());
                items.put(4,eq.getChestplate()); items.put(5,eq.getHelmet());
            }
            batch.add(Packets.equipment(base.id(),items));
        }
        Packets.bundle(p,batch);
    }
    public final class PlayerChannelHandlerImpl implements PlayerChannelHandler {
        private final BasePlayerImpl base;
        private final Player player;
        private final Set<Integer> tracked = ConcurrentHashMap.newKeySet();
        PlayerChannelHandlerImpl(PlatformPlayer viewer) {
            base = new BasePlayerImpl(viewer);
            player = base.entity();
            Packets.clicks(player,"bettermodel_interaction",(id,attack) -> {
                var hit = HitBoxImpl.ACTIVE.get(id);
                if (hit!=null) viewer.task(() -> hit.interact(viewer,attack));
            });
        }
        public BasePlayer base() { return base; }
        public boolean isModEnabled() { return false; }
        public void sendEntityData(EntityTrackerRegistry registry) {
            tracked.remove(registry.entity().id());
            visibility(this,registry,EntityHideOption.FALSE);
        }
        public void close() {
            if (player.isOnline()) {
                Packets.clicks(player,"bettermodel_interaction",null);
                for (int id : tracked) {
                    var registry = EntityTrackerRegistry.registry(id);
                    if (registry!=null) sendEntityData(registry);
                }
            }
            tracked.clear();
        }
    }
}
