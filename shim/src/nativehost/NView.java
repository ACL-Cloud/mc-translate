package nativehost;

import static nativehost.Convert.json;

import com.google.common.base.Preconditions;
import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.sign.Side;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.mockbukkit.mockbukkit.map.MapCanvasMock;
import org.mockbukkit.mockbukkit.map.MapViewMock;
import org.mockbukkit.mockbukkit.util.BungeeComponentUtils;

/** What one player is shown, and no one else: the server keeps no trace of most of it. */
abstract class NView extends CraftHumanEntity {
    protected NView(NServer server, String name, UUID id) { super(server, name, id); }

    protected abstract void tell(String op, Object... a);
    private void send(byte[] packet) { Packets.send(this, packet); }
    private static Component old(String s) { return LegacyComponentSerializer.legacySection().deserialize(s == null ? "" : s); }

    // Titles
    private int in = 10, stay = 70, out = 20;
    private Component subtitle = Component.empty();
    private static Component text(BaseComponent... c) { return c == null || c.length == 0 || c[0] == null ? null : BungeeComponentUtils.deserialize(c); }
    @Override public void setTitleTimes(int i, int s, int o) { if (i >= 0) in = i; if (s >= 0) stay = s; if (o >= 0) out = o; }
    @Override public void setSubtitle(BaseComponent[] s) { subtitle = Objects.requireNonNullElse(text(s), Component.empty()); }
    @Override public void setSubtitle(BaseComponent s) { setSubtitle(new BaseComponent[]{s}); }
    @Override public void showTitle(BaseComponent[] t) { tell("p.title", json(Objects.requireNonNullElse(text(t), Component.empty())), json(subtitle), in, stay, out); }
    @Override public void showTitle(BaseComponent t) { showTitle(new BaseComponent[]{t}); }
    @Override public void showTitle(BaseComponent[] t, BaseComponent[] s, int i, int st, int o) { setTitleTimes(i, st, o); setSubtitle(s); showTitle(t); }
    @Override public void showTitle(BaseComponent t, BaseComponent s, int i, int st, int o) { setTitleTimes(i, st, o); setSubtitle(s); showTitle(t); }
    @Override public void sendTitle(com.destroystokyo.paper.Title t) { showTitle(t.getTitle(), t.getSubtitle(), t.getFadeIn(), t.getStay(), t.getFadeOut()); }
    @Override public void updateTitle(com.destroystokyo.paper.Title t) { sendTitle(t); }
    @Override public void hideTitle() { tell("p.notitle"); }
    @Override public <T> void sendTitlePart(net.kyori.adventure.title.TitlePart<T> part, T value) {
        if (part == net.kyori.adventure.title.TitlePart.TIMES) {
            var t = (net.kyori.adventure.title.Title.Times) value;
            setTitleTimes((int) t.fadeIn().toMillis() / 50, (int) t.stay().toMillis() / 50, (int) t.fadeOut().toMillis() / 50);
        } else if (part == net.kyori.adventure.title.TitlePart.SUBTITLE) subtitle = (Component) value;
        else tell("p.title", json((Component) value), json(subtitle), in, stay, out);
    }
    @Override public void sendActionBar(char c, String m) { sendActionBar(ChatColor.translateAlternateColorCodes(c, m)); }
    @Override public void sendActionBar(BaseComponent... m) { sendActionBar(BungeeComponentUtils.deserialize(m)); }

    // Player list
    private Component header = Component.empty(), footer = Component.empty();
    private void list(Component h, Component f) { header = h == null ? Component.empty() : h; footer = f == null ? Component.empty() : f; tell("p.tablist", json(header), json(footer)); }
    @Override public Component playerListHeader() { return header; }
    @Override public Component playerListFooter() { return footer; }
    @Override public String getPlayerListHeader() { return LegacyComponentSerializer.legacySection().serialize(header); }
    @Override public String getPlayerListFooter() { return LegacyComponentSerializer.legacySection().serialize(footer); }
    @Override public void sendPlayerListHeader(Component h) { list(h, footer); }
    @Override public void sendPlayerListFooter(Component f) { list(header, f); }
    @Override public void sendPlayerListHeaderAndFooter(Component h, Component f) { list(h, f); }
    @Override public void setPlayerListHeader(String h) { list(old(h), footer); }
    @Override public void setPlayerListFooter(String f) { list(header, old(f)); }
    @Override public void setPlayerListHeaderFooter(String h, String f) { list(old(h), old(f)); }
    @Override public void setPlayerListHeaderFooter(BaseComponent[] h, BaseComponent[] f) { list(text(h), text(f)); }
    @Override public void setPlayerListHeaderFooter(BaseComponent h, BaseComponent f) { list(text(h), text(f)); }
    @Override public void setPlayerListName(String n) { playerListName(n == null ? null : old(n)); }
    @Override public void setPlayerListOrder(int order) { super.setPlayerListOrder(order); tell("p.order", order); }
    @Override public boolean unlistPlayer(Player p) { boolean done = super.unlistPlayer(p); if (done) listed(p, false); return done; }
    @Override public boolean listPlayer(Player p) { boolean done = super.listPlayer(p); if (done) listed(p, true); return done; }
    private void listed(Player p, boolean yes) { send(Packets.info(8, List.of(new Packets.Profile(p.getUniqueId(), p.getName(), List.of(), 0, yes, 0, null, 0, true)))); }

    // Sound
    @Override public void stopSound(Sound s) { stopSound(s, null); }
    @Override public void stopSound(String s) { stopSound(s, null); }
    @Override public void stopSound(Sound s, SoundCategory c) { stopSound(Registry.SOUNDS.getKey(s).toString(), c); }
    @Override public void stopSound(String s, SoundCategory c) { send(Packets.silence(s, c)); }
    @Override public void stopSound(SoundCategory c) { send(Packets.silence(null, c)); }
    @Override public void stopAllSounds() { send(Packets.silence(null, null)); }
    @Override public void stopSound(net.kyori.adventure.sound.SoundStop s) {
        send(Packets.silence(s.sound() == null ? null : s.sound().asString(), s.source() == null ? null : source(s.source())));
    }
    static SoundCategory source(net.kyori.adventure.sound.Sound.Source s) {
        return SoundCategory.valueOf(switch (s) { case RECORD -> "RECORDS"; case BLOCK -> "BLOCKS"; case PLAYER -> "PLAYERS"; default -> s.name(); });
    }

    // Blocks and what happens to them
    /** A material stands for its block, as before 1.13. */
    static Object data(Effect effect, Object data) { return data instanceof Material m && effect.getData() == BlockData.class ? m.createBlockData() : data; }
    static byte[] effect(Location l, Effect effect, Object data) {
        int n = switch (data) {
            case null -> effect == Effect.ELECTRIC_SPARK ? -1 : 0;
            case Integer i -> i;
            case Boolean b -> b ? 1 : 0;
            case Axis a -> a.ordinal();
            case BlockFace f -> switch (f) { case DOWN -> 0; case UP -> 1; case NORTH -> 2; case SOUTH -> 3; case WEST -> 4; case EAST -> 5; default -> 0; };
            case BlockData b -> state(b);
            case Color c -> c.asRGB();
            case Material m -> effect == Effect.RECORD_PLAY ? 0 : state(m.createBlockData());
            default -> 0;
        };
        return Packets.effect(effect.getId(), l, n, false);
    }
    static int state(BlockData b) { return Blocks.id(b.getAsString()); }
    @Override public void playEffect(Location l, Effect effect, int data) {
        send(effect(l, effect, data));
    }
    @Override public <T> void playEffect(Location l, Effect effect, T data) { Object d = data(effect, data); super.playEffect(l, effect, d); send(effect(l, effect, d)); }
    @Override public void sendBlockChange(Location l, BlockData b) { super.sendBlockChange(l, b); send(Packets.block(l, state(b))); }
    @Override public void sendBlockDamage(Location l, float progress) { sendBlockDamage(l, progress, getEntityId()); }
    @Override public void sendBlockDamage(Location l, float progress, int id) {
        Preconditions.checkArgument(progress >= 0 && progress <= 1, "progress must be between 0.0 and 1.0 (inclusive)");
        super.sendBlockDamage(l, progress, id);
        // Another player's cracks: a client ignores those said to be its own.
        send(Packets.cracks(id == getEntityId() ? -id - 1 : id, l, progress == 0 ? -1 : Math.min(9, (int) (9 * progress))));
    }
    @Override public void sendSignChange(Location l, List<? extends Component> lines, DyeColor color, boolean glowing) {
        super.sendSignChange(l, lines, color, glowing);
        send(Packets.signText(l, lines == null ? new Component[4] : lines.toArray(new Component[0]), color, glowing));
    }
    @Override public void sendSignChange(Location l, String[] lines, DyeColor color, boolean glowing) {
        super.sendSignChange(l, lines, color, glowing);
        send(Packets.signText(l, lines == null ? new Component[4] : Arrays.stream(lines).map(NView::old).toArray(Component[]::new), color, glowing));
    }
    @Override public void sendBlockUpdate(Location l, TileState state) {
        if (state instanceof org.bukkit.block.Sign s) send(Packets.signText(l, s.getSide(Side.FRONT).lines().toArray(new Component[0]), s.getSide(Side.FRONT).getColor(), s.getSide(Side.FRONT).isGlowingText()));
    }
    @Override public void openVirtualSign(io.papermc.paper.math.Position at, Side side) { send(Packets.sign(at.toLocation(getWorld()), side == Side.FRONT)); }
    @Override public void openSign(org.bukkit.block.Sign sign, Side side) { tell("p.sign", sign.getX(), sign.getY(), sign.getZ(), side == Side.FRONT); }

    // Items
    @Override public void openBook(ItemStack book) {
        Preconditions.checkArgument(book.getType() == Material.WRITTEN_BOOK, "Book must be Material.WRITTEN_BOOK");
        int slot = 36 + getInventory().getHeldItemSlot();
        ItemStack held = getInventory().getItemInMainHand();
        send(Packets.slot(0, 0, slot, book));
        send(Packets.book(false));
        send(Packets.slot(0, 0, slot, held));
    }
    @Override public void sendEquipmentChange(LivingEntity e, EquipmentSlot slot, ItemStack item) { sendEquipmentChange(e, Collections.singletonMap(slot, item)); }
    @Override public void sendEquipmentChange(LivingEntity e, Map<EquipmentSlot, ItemStack> items) {
        Map<Integer, ItemStack> slots = new LinkedHashMap<>();
        items.forEach((slot, item) -> slots.put(switch (slot) { case HAND -> 0; case OFF_HAND -> 1; case FEET -> 2; case LEGS -> 3; case CHEST -> 4; case HEAD -> 5; case BODY -> 6; case SADDLE -> 7; }, item));
        if (!slots.isEmpty()) send(Packets.equipment(e.getEntityId(), slots));
    }
    private final Map<String, Integer> cooldowns = new java.util.concurrent.ConcurrentHashMap<>();
    private static String group(ItemStack s) {
        var c = s.getData(io.papermc.paper.datacomponent.DataComponentTypes.USE_COOLDOWN);
        return (c == null || c.cooldownGroup() == null ? s.getType().getKey() : c.cooldownGroup()).asString();
    }
    private int left(String group) { return Math.max(0, cooldowns.getOrDefault(group, 0) - Bukkit.getCurrentTick()); }
    @Override public void setCooldown(net.kyori.adventure.key.Key group, int ticks) {
        Preconditions.checkArgument(ticks >= 0, "Cooldown ticks must be greater than or equal to 0");
        if (ticks == 0) cooldowns.remove(group.asString()); else cooldowns.put(group.asString(), Bukkit.getCurrentTick() + ticks);
        tell("p.cooldown", group.asString(), ticks);
    }
    @Override public int getCooldown(net.kyori.adventure.key.Key group) { return left(group.asString()); }
    @Override public void setCooldown(ItemStack s, int ticks) { setCooldown(net.kyori.adventure.key.Key.key(group(s)), ticks); }
    @Override public int getCooldown(ItemStack s) { return left(group(s)); }
    @Override public boolean hasCooldown(ItemStack s) { return getCooldown(s) > 0; }

    // The player itself
    private float walk = 0.2f, fly = 0.1f;
    private static void speed(float v) { Preconditions.checkArgument(v >= -1 && v <= 1, "Speed value (%s) need to be between -1f and 1f", v); }
    @Override public float getWalkSpeed() { return walk; }
    @Override public void setWalkSpeed(float v) {
        speed(v);
        walk = v;
        tell("p.speed", "walk", v / 2);
        var a = getAttribute(org.bukkit.attribute.Attribute.MOVEMENT_SPEED);
        if (a != null) a.setBaseValue(v / 2);
    }
    @Override public float getFlySpeed() { return fly; }
    @Override public void setFlySpeed(float v) { speed(v); fly = v; tell("p.speed", "fly", v / 2); }
    @Override public void setSneaking(boolean v) { tell("p.move", "sneak", v); }
    @Override public void setSprinting(boolean v) { tell("p.move", "sprint", v); }
    @Override public void setSleepingIgnored(boolean v) { super.setSleepingIgnored(v); tell("p.move", "nosleep", v); }
    @Override public void swingMainHand() { tell("p.swing", false); }
    @Override public void swingOffHand() { tell("p.swing", true); }
    @Override public void swingHand(EquipmentSlot hand) { tell("p.swing", hand == EquipmentSlot.OFF_HAND); }
    @Override public void sendHurtAnimation(float yaw) { send(Packets.hurt(getEntityId(), yaw + 90)); }
    @Override public void playHurtAnimation(float yaw) { sendHurtAnimation(yaw); }
    @Override public void sendHealthUpdate(double health, int food, float saturation) { send(Packets.health((float) health, food, saturation)); }
    @Override public void sendHealthUpdate() { sendHealthUpdate(getHealth(), getFoodLevel(), getSaturation()); }
    @Override public void sendExperienceChange(float progress, int level) { super.sendExperienceChange(progress, level); send(Packets.experience(progress, level, 0)); }
    @Override public void sendPotionEffectChange(LivingEntity e, PotionEffect p) {
        send(Packets.addEffect(e.getEntityId(), p.getType().getId() - 1, p.getAmplifier(), p.getDuration(), (p.isAmbient() ? 1 : 0) | (p.hasParticles() ? 2 : 0) | (p.hasIcon() ? 4 : 0)));
    }
    @Override public void sendPotionEffectChangeRemove(LivingEntity e, PotionEffectType t) { send(Packets.removeEffect(e.getEntityId(), t.getId() - 1)); }
    @Override public void showWinScreen() { send(Packets.win()); }
    @Override public void transfer(String host, int port) { tell("p.transfer", host, port); }
    @Override public void storeCookie(NamespacedKey key, byte[] value) { super.storeCookie(key, value); send(Packets.cookie(key.toString(), value)); }

    // The sky and the world around
    @Override public void setPlayerTime(long time, boolean relative) {
        super.setPlayerTime(time, relative);
        if (relative && time == 0) tell("p.time"); else tell("p.time", getPlayerTime(), relative ? time : null);
    }
    @Override public void setPlayerWeather(WeatherType w) { super.setPlayerWeather(w); weather(w); }
    @Override public void resetPlayerWeather() { if (getPlayerWeather() == null) return; super.resetPlayerWeather(); weather(null); }
    private void weather(WeatherType w) {
        boolean rain = w == null ? getWorld().hasStorm() : w == WeatherType.DOWNFALL;
        tell("p.weather", w == null ? null : rain);
        send(Packets.gameEvent(rain ? 1 : 2, 0));
        send(Packets.gameEvent(7, rain ? 1 : 0));
    }
    private List<Object> border;
    /** A border of the player's own, sent when it changes; the world's own one after it. */
    void border() {
        WorldBorder b = getWorldBorder();
        if (b == null && border == null) return;
        WorldBorder shown = b == null ? getWorld().getWorldBorder() : b;
        List<Object> now = List.of(shown.getCenter().getX(), shown.getCenter().getZ(), shown.getSize(), shown.getWarningDistance(), shown.getWarningTimeTicks());
        if (b != null && now.equals(border)) return;
        send(Packets.border((double) now.get(0), (double) now.get(1), (double) now.get(2), (double) now.get(2), 0, 29999984, (int) now.get(3), (int) now.get(4)));
        border = b == null ? null : now;
    }
    private Location compass;
    @Override public Location getCompassTarget() { return compass == null ? getWorld().getSpawnLocation() : compass.clone(); }
    @Override public void setCompassTarget(Location l) { compass = l.clone(); send(Packets.compass(l)); }
    @Override public void sendMap(org.bukkit.map.MapView map) {
        if (!(map instanceof MapViewMock view)) return;
        MapCanvasMock canvas = new MapCanvasMock(view);
        for (var r : view.getRenderers()) { r.initialize(view); r.render(view, canvas, this); }
        byte[] colors = new byte[128 * 128];
        for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) colors[y * 128 + x] = canvas.getPixel(x, y);
        List<Packets.Icon> icons = new ArrayList<>();
        for (int i = 0; i < canvas.getCursors().size(); i++) {
            var c = canvas.getCursors().getCursor(i);
            if (c.isVisible()) icons.add(new Packets.Icon(c.getRawType(), c.getX(), c.getY(), c.getDirection(), c.caption()));
        }
        send(Packets.map(view.getId(), view.getScale().getValue(), view.isLocked(), icons, 0, 0, 128, 128, colors));
    }

    // Chat
    @Override public void addCustomChatCompletions(Collection<String> c) { super.addCustomChatCompletions(c); tell("p.complete", "add", List.copyOf(c)); }
    @Override public void removeCustomChatCompletions(Collection<String> c) { super.removeCustomChatCompletions(c); tell("p.complete", "remove", List.copyOf(c)); }
    @Override public void setCustomChatCompletions(Collection<String> c) { super.setCustomChatCompletions(c); tell("p.complete", "set", List.copyOf(c)); }

    // Resource packs
    private void pack(UUID id, String url, String hash, Component prompt, boolean force, boolean alone) {
        if (alone) removeResourcePacks();
        tell("p.pack", id.toString(), url, hash == null ? "" : hash, force, prompt == null ? null : json(prompt));
    }
    private static UUID of(String url) { return UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
    private static String hex(byte[] b) { return b == null ? "" : HexFormat.of().formatHex(b); }
    private static Component prompt(String s) { return s == null ? null : old(s); }
    @Override public void setResourcePack(String u) { pack(of(u), u, "", null, false, true); }
    @Override public void setResourcePack(String u, byte[] h) { pack(of(u), u, hex(h), null, false, true); }
    @Override public void setResourcePack(String u, byte[] h, String p) { pack(of(u), u, hex(h), prompt(p), false, true); }
    @Override public void setResourcePack(String u, byte[] h, boolean f) { pack(of(u), u, hex(h), null, f, true); }
    @Override public void setResourcePack(String u, byte[] h, String p, boolean f) { pack(of(u), u, hex(h), prompt(p), f, true); }
    @Override public void setResourcePack(String u, byte[] h, Component p, boolean f) { pack(of(u), u, hex(h), p, f, true); }
    @Override public void setResourcePack(String u, String h) { pack(of(u), u, h, null, false, true); }
    @Override public void setResourcePack(String u, String h, boolean f) { pack(of(u), u, h, null, f, true); }
    @Override public void setResourcePack(String u, String h, boolean f, Component p) { pack(of(u), u, h, p, f, true); }
    @Override public void setResourcePack(UUID id, String u, String h, Component p, boolean f) { pack(id, u, h, p, f, true); }
    @Override public void setResourcePack(UUID id, String u, byte[] h, Component p, boolean f) { pack(id, u, hex(h), p, f, true); }
    @Override public void setResourcePack(UUID id, String u, byte[] h, String p, boolean f) { pack(id, u, hex(h), prompt(p), f, true); }
    @Override public void addResourcePack(UUID id, String u, byte[] h, String p, boolean f) { pack(id, u, hex(h), prompt(p), f, false); }
    @Override public void removeResourcePack(UUID id) { tell("p.unpack", id.toString()); }
    @Override public void removeResourcePacks() { tell("p.unpack"); }
    @Override public void sendResourcePacks(net.kyori.adventure.resource.ResourcePackRequest r) {
        if (r.replace()) removeResourcePacks();
        for (var p : r.packs()) pack(p.id(), p.uri().toString(), p.hash(), r.prompt(), r.required(), false);
    }
    private volatile org.bukkit.event.player.PlayerResourcePackStatusEvent.Status pack;
    void packed(org.bukkit.event.player.PlayerResourcePackStatusEvent.Status s) { pack = s; }
    @Override public org.bukkit.event.player.PlayerResourcePackStatusEvent.Status getResourcePackStatus() { return pack; }
}
