package nativehost;

import static nativehost.Convert.*;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Entity;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import io.papermc.paper.entity.TeleportFlag;
import org.mockbukkit.mockbukkit.world.WorldMock;

/** A connected player: state lives in the server, plugin-side bookkeeping in the base class. */
public class NPlayer extends NView {
    private final String id;
    private final int entityId;
    private final InetSocketAddress address;
    private boolean live;
    volatile boolean connected = true;
    Menus.Open menu;
    private final NInventory inventory;

    protected NPlayer(NServer server, UUID uuid, String name, int entityId, String ip) {
        super(server, name, uuid);
        this.id = uuid.toString();
        this.entityId = entityId;
        // "1.2.3.4:5678", "[::1]:5678" or without port.
        var m = java.util.regex.Pattern.compile("/?(?:\\[(.+)]|([^:]+)|(.*:.*:.*?))(?::(\\d+))?").matcher(ip);
        boolean ok = m.matches();
        String host = !ok ? "" : m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
        this.address = new InetSocketAddress(host.isEmpty() ? "127.0.0.1" : host, ok && m.group(4) != null ? Integer.parseInt(m.group(4)) : 0);
        this.inventory = new NInventory(this);
        this.statistics = new NStatistics(id);
        this.live = true;
        this.entityLink = new NEntityLink(this);
    }

    private Object ask(String op, Object... a) {
        Object[] all = new Object[a.length + 1];
        all[0] = id;
        System.arraycopy(a, 0, all, 1, a.length);
        try { return Host.call(op, all); }
        catch (IllegalStateException e) {
            // As with a player that left on Paper: nothing happens.
            if (e.getMessage() != null && e.getMessage().endsWith("player is not online")) return null;
            throw e;
        }
    }

    @Override protected void tell(String op, Object... a) {
        if (!live || !connected) return;
        Object[] all = new Object[a.length + 1];
        all[0] = id;
        System.arraycopy(a, 0, all, 1, a.length);
        Host.cast(op, all);
    }

    // Text
    @Override public void sendMessage(Component m) { tell("p.msg", json(m), false); }
    /** Each line is a message of its own, and goes on in the colour of the one before. */
    @Override public void sendRawMessage(String m) {
        if (m == null) return;
        String codes = "";
        for (String line : m.split("\n", -1)) {
            // A colour of its own puts an end to what the line above left.
            if (!line.matches("(?i)§[0-9a-frx].*")) line = codes + line;
            sendMessage(OldText.read(line));
            codes = org.bukkit.ChatColor.getLastColors(line);
        }
    }
    @Override public void sendRawMessage(UUID s, String m) { sendRawMessage(m); }
    @Override public void sendMessage(String m) { if (!conversationTracker.isConversingModaly()) sendRawMessage(m); }
    @Override public void sendMessage(String... m) { for (String x : m) sendMessage(x); }
    @Override public void sendMessage(UUID s, String m) { sendMessage(m); }
    @Override public void sendMessage(UUID s, String... m) { sendMessage(m); }
    @Override public void sendActionBar(Component m) { tell("p.msg", json(m), true); }
    @Override public void sendActionBar(String m) { sendActionBar(OldText.read(m)); }
    @Override public void sendTitle(String t, String s) { sendTitle(t, s, 10, 70, 20); }
    @Override public void sendTitle(String t, String s, int in, int stay, int out) {
        tell("p.title", json(OldText.read(t == null ? "" : t)), json(OldText.read(s == null ? "" : s)), in, stay, out);
    }
    @Override public void showTitle(Title t) {
        Title.Times x = t.times() == null ? Title.DEFAULT_TIMES : t.times();
        tell("p.title", json(t.title()), json(t.subtitle()), ticks(x.fadeIn()), ticks(x.stay()), ticks(x.fadeOut()));
    }
    private static long ticks(Duration d) { return d.toMillis() / 50; }
    @Override public void resetTitle() { tell("p.notitle"); }
    @Override public void clearTitle() { tell("p.notitle"); }
    @Override public void displayName(Component c) { super.displayName(c); }
    @Override public void playerListName(Component c) { super.playerListName(c); if (live) tell("p.listname", c == null ? null : json(c)); }

    // Sound
    private void sound(Location l, String s, SoundCategory c, float v, float p) { tell("p.sound", place(l), s, low(c), v, p); }
    private static String key(Sound s) { return Registry.SOUNDS.getKey(s).toString(); }
    @Override public void hideEntity(org.bukkit.plugin.Plugin plugin, Entity e) { super.hideEntity(plugin, e); sight(e); }
    @Override public void showEntity(org.bukkit.plugin.Plugin plugin, Entity e) { super.showEntity(plugin, e); sight(e); }
    @Override public void hidePlayer(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Player p) { super.hidePlayer(plugin, p); sight(p); }
    @Override public void showPlayer(org.bukkit.plugin.Plugin plugin, org.bukkit.entity.Player p) { super.showPlayer(plugin, p); sight(p); }
    @Override public void hidePlayer(org.bukkit.entity.Player p) { super.hidePlayer(p); sight(p); }
    @Override public void showPlayer(org.bukkit.entity.Player p) { super.showPlayer(p); sight(p); }
    private void sight(Entity e) { if (e instanceof org.bukkit.entity.Player p && p != this) Host.cast("p.sight", getUniqueId().toString(), p.getUniqueId().toString(), canSee(e)); }
    @Override public void playSound(Location l, String s, float v, float p) { sound(l, s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, Sound s, float v, float p) { sound(l, key(s), SoundCategory.MASTER, v, p); }
    @Override public void playSound(Entity e, Sound s, float v, float p) { sound(e.getLocation(), key(s), SoundCategory.MASTER, v, p); }
    @Override public void playSound(Entity e, String s, float v, float p) { sound(e.getLocation(), s, SoundCategory.MASTER, v, p); }
    @Override public void playSound(Location l, String s, SoundCategory c, float v, float p) { sound(l, s, c, v, p); }
    @Override public void playSound(Location l, Sound s, SoundCategory c, float v, float p) { sound(l, key(s), c, v, p); }
    @Override public void playSound(Entity e, String s, SoundCategory c, float v, float p) { sound(e.getLocation(), s, c, v, p); }
    @Override public void playSound(Entity e, Sound s, SoundCategory c, float v, float p) { sound(e.getLocation(), key(s), c, v, p); }
    @Override public void playSound(net.kyori.adventure.sound.Sound s) { sound(getLocation(), s.name().asString(), SoundCategory.MASTER, s.volume(), s.pitch()); }

    // Skin
    @Override public com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile() {
        var profile = super.getPlayerProfile();
        var skin = Skins.of(this);
        if (skin != null) profile.setProperty(skin);
        return profile;
    }
    @Override public void setPlayerProfile(com.destroystokyo.paper.profile.PlayerProfile profile) {
        super.setPlayerProfile(profile);
        var skin = profile.getProperties().stream().filter(x -> x.getName().equals("textures")).findFirst().orElse(null);
        Skins.set(this, skin == null ? null : skin.getValue(), skin == null ? null : skin.getSignature());
        for (var o : Host.server.getOnlinePlayers()) if (o != this && o.canSee((Entity) this)) {
            Host.cast("p.sight", o.getUniqueId().toString(), getUniqueId().toString(), false);
            Host.cast("p.sight", o.getUniqueId().toString(), getUniqueId().toString(), true);
        }
        Skins.refresh(this);
    }
    /** The name in the player list, or null for the usual one. */
    Component listName() { Component c = playerListName(); return c == null || c.equals(Component.text(getName())) ? null : c; }
    /** Puts the player where it is, for a client that forgot. */
    void putBack() { ask("p.tp", place(getLocation()), "PLUGIN"); }

    // Place
    private volatile Location last;
    /** Where the player was seen last, for one who has just left. */
    @Override public Location getLocation() {
        Object now = live && connected ? ask("p.loc") : null;
        if (now != null) last = place(now);
        return last == null ? super.getLocation() : last.clone();
    }
    @Override public Location getLocation(Location l) { Location n = getLocation(); if (l != null) { l.set(n.getX(), n.getY(), n.getZ()); l.setWorld(n.getWorld()); l.setYaw(n.getYaw()); l.setPitch(n.getPitch()); } return l; }
    @Override public WorldMock getWorld() { WorldMock w = checking; return w != null ? w : (WorldMock) getLocation().getWorld(); }
    /** The world, while the rights to the commands are looked at. */
    volatile WorldMock checking;
    @Override public Location getEyeLocation() { return getLocation().add(0, 1.62, 0); }
    @Override public double getX() { return getLocation().getX(); }
    @Override public double getY() { return getLocation().getY(); }
    @Override public double getZ() { return getLocation().getZ(); }
    @Override public float getYaw() { return getLocation().getYaw(); }
    @Override public float getPitch() { return getLocation().getPitch(); }
    void remember(Location l) { super.setLocation(l); }
    @Override public boolean teleport(Location l) { return teleport(l, TeleportCause.PLUGIN); }
    @Override public boolean teleport(Location l, TeleportCause c) {
        com.google.common.base.Preconditions.checkArgument(l != null, "location cannot be null");
        com.google.common.base.Preconditions.checkArgument(l.getWorld() != null, "location.world cannot be null");
        l.checkFinite();
        return b(ask("p.tp", place(l), c.name()));
    }
    @Override public boolean teleport(Location l, TeleportCause c, TeleportFlag... f) { return teleport(l, c); }
    @Override public boolean teleport(Entity e) { return teleport(e.getLocation()); }
    @Override public boolean teleport(Entity e, TeleportCause c) { return teleport(e.getLocation(), c); }
    @Override public CompletableFuture<Boolean> teleportAsync(Location l, TeleportCause c, TeleportFlag... f) { return l.getWorld().getChunkAtAsync(l).thenApply(x -> teleport(l, c)); }
    @Override public Vector getVelocity() { List<Object> v = list(ask("p.vel")); return new Vector(d(v.get(0)), d(v.get(1)), d(v.get(2))); }
    @Override public void setVelocity(Vector v) { tell("p.setvel", v.getX(), v.getY(), v.getZ()); }
    @Override public Location getRespawnLocation() { Object o = ask("p.bed"); return o == null ? null : place(o); }
    @Override public Location getRespawnLocation(boolean check) { return getRespawnLocation(); }
    @Override public Location getPotentialBedLocation() { return getRespawnLocation(); }
    @Override public Location getPotentialRespawnLocation() { return getRespawnLocation(); }
    @Override public Location getBedSpawnLocation() { return getRespawnLocation(); }
    @Override public void setRespawnLocation(Location l, boolean force) {
        if (l == null) ask("p.setbed");
        else if (force || org.bukkit.Tag.BEDS.isTagged(l.getBlock().getType())) ask("p.setbed", place(l), force);
    }

    // State
    private double num(String n) { return d(ask("p.get", n)); }
    private void put(String n, Object v) { if (live) ask("p.set", n, v); }
    boolean before;
    long first;
    private final long since = System.currentTimeMillis();
    @Override public boolean hasPlayedBefore() { return before; }
    @Override public long getFirstPlayed() { return before ? first : since; }
    @Override public long getLastPlayed() { return since; }
    @Override public long getLastLogin() { return since; }
    @Override public long getLastSeen() { return System.currentTimeMillis(); }
    @Override public boolean isOnline() { return connected; }
    @Override public boolean isConnected() { return connected; }
    @Override public int getEntityId() { return entityId; }
    @Override public double getHealth() { return live ? num("health") : 20; }
    @Override public void setHealth(double v) { if (v < 0 || v > getMaxHealth()) throw new IllegalArgumentException("Health must be between 0 and " + getMaxHealth() + ", but was " + v); put("health", v); }
    @Override public double getMaxHealth() { return live ? num("maxhealth") : 20; }
    @Override public boolean isDead() { return live && num("health") <= 0; }
    @Override public boolean isValid() { return connected && !isDead(); }
    @Override public int getFoodLevel() { return (int) num("food"); }
    @Override public void setFoodLevel(int v) { put("food", v); }
    @Override public float getSaturation() { return (float) num("saturation"); }
    @Override public void setSaturation(float v) { put("saturation", v); }
    @Override public float getExhaustion() { return (float) num("exhaustion"); }
    @Override public void setExhaustion(float v) { put("exhaustion", v); }
    @Override public int getLevel() { return (int) num("level"); }
    @Override public void setLevel(int v) { put("level", v); }
    @Override public float getExp() { return (float) num("exp"); }
    @Override public void setExp(float v) { put("exp", v); }
    @Override public int getTotalExperience() { return (int) num("totalexp"); }
    @Override public void giveExp(int v) { put("addexp", v); }
    @Override public void giveExpLevels(int v) { put("addlevels", v); }
    @Override public int getFireTicks() { return (int) num("fire"); }
    @Override public void setFireTicks(int v) { put("fire", v); }
    @Override public float getFallDistance() { return (float) num("fall"); }
    @Override public void setFallDistance(float v) { put("fall", v); }
    @Override public int getPing() { return (int) num("ping"); }
    @Override public boolean isFlying() { return live && num("flying") != 0; }
    @Override public void setFlying(boolean v) { if (v && !getAllowFlight()) throw new IllegalArgumentException("Player is not allowed to fly (check #getAllowFlight())"); put("flying", v ? 1 : 0); }
    @Override public boolean getAllowFlight() { return live && num("allowflight") != 0; }
    @Override public void setAllowFlight(boolean v) { put("allowflight", v ? 1 : 0); }
    @Override public boolean isSneaking() { return live && num("sneaking") != 0; }
    @Override public boolean isSprinting() { return live && num("sprinting") != 0; }
    @Override public boolean isOnGround() { return live && num("ground") != 0; }
    @Override public boolean isSleeping() { return live && num("sleeping") != 0; }
    // Asked thousands of times in a row by plugins that check what a player may use: the server's answer holds for one tick.
    private boolean op;
    private long opAsked = System.nanoTime() - 1_000_000_000;
    @Override public boolean isOp() {
        if (!live || !connected) return false;
        long now = System.nanoTime();
        if (now - opAsked > 50_000_000) {
            boolean was = op;
            op = num("op") != 0;
            opAsked = now;
            // Made or unmade an operator by the server: the rights that come with it follow.
            if (op != was) recalculatePermissions();
        }
        return op;
    }
    @Override public void setOp(boolean v) { if (live) { put("op", v ? 1 : 0); op = v; recalculatePermissions(); } }
    @Override public GameMode getGameMode() { return live ? GameMode.valueOf((String) ask("p.mode")) : GameMode.SURVIVAL; }
    @Override public void setGameMode(GameMode m) { if (live) ask("p.setmode", m.name()); }
    private volatile String locale = "en_us";
    /** Asked in plugins' own threads too, some of which end after the player has left. */
    @Override public String getLocale() { return ask("p.locale") instanceof String s ? locale = s : locale; }
    @Override public Locale locale() { String[] p = getLocale().split("_"); return p.length > 1 ? Locale.of(p[0], p[1]) : Locale.of(p[0]); }
    @Override public InetSocketAddress getAddress() { return address; }
    /** The address typed by the player. */
    InetSocketAddress asked;
    @Override public InetSocketAddress getVirtualHost() { return asked; }
    @Override public java.net.SocketAddress getSocketAddress() { return address; }
    @Override public void damage(double v) { put("damage", v); }
    @Override public void kickPlayer(String m) { kick(OldText.read(m == null ? "" : m)); }
    @Override public void kick() { kick(Component.translatable("multiplayer.disconnect.kicked")); }
    @Override public void kick(Component m) { ask("p.kick", json(m == null ? Component.empty() : m)); }
    @Override public void kick(Component m, PlayerKickEvent.Cause c) { kick(m); }
    @Override public void chat(String m) {
        if (m.startsWith("/")) ask("p.chat", m); else Events.say(this, m);
    }
    @Override public boolean performCommand(String c) { return Host.server.dispatchCommand(this, c); }
    @Override public void updateCommands() { allowed = null; Main.allow(this); }
    /** Commands this player may use, as last told to the server. */
    java.util.Map<String, Boolean> allowed;

    // Items
    @Override public PlayerInventory getInventory() { return inventory == null ? super.getInventory() : inventory; }
    @Override public ItemStack getItemInHand() { return getInventory().getItemInMainHand(); }
    @Override public void setItemInHand(ItemStack s) { getInventory().setItemInMainHand(s); }
    @Override public void updateInventory() { }
    @Override public InventoryView openInventory(Inventory inv) { return Menus.open(this, inv); }
    @Override public void openInventory(InventoryView view) { Menus.open(this, view); }
    InventoryView baseOpen(InventoryView view) {
        base = true;
        try { super.openInventory(view); return super.getOpenInventory(); } finally { base = false; }
    }
    private boolean base;
    InventoryView baseOpen(Inventory inv) {
        base = true;
        try { return super.openInventory(inv); } finally { base = false; }
    }
    private ItemStack clicked;
    /** What the player held when the click being handled was made; null after it. */
    void clicking(ItemStack held) { clicked = held; }
    @Override public ItemStack getItemOnCursor() {
        if (clicked != null) return clicked;
        ItemStack s = item(ask("i.cursor"));
        return s == null ? ItemStack.empty() : s;
    }
    @Override public void setItemOnCursor(ItemStack s) {
        if (clicked != null) clicked = s == null ? ItemStack.empty() : s;
        else tell("i.setcursor", item(s));
    }

    @Override public void inventoryTitleChanged(InventoryView v) { if (menu != null && menu.view == v) title(v.title()); }
    /** Another title for the open menu, which stays as it is. */
    void title(net.kyori.adventure.text.Component title) { tell("p.guititle", json(title)); }
    void baseClose() {
        base = true;
        try { super.closeInventory(org.bukkit.event.inventory.InventoryCloseEvent.Reason.PLUGIN); } finally { base = false; }
    }
    @Override public void closeInventory() { closeInventory(org.bukkit.event.inventory.InventoryCloseEvent.Reason.PLUGIN); }
    @Override public void closeInventory(org.bukkit.event.inventory.InventoryCloseEvent.Reason r) { if (live && !base) Menus.close(this, true); else super.closeInventory(r); }

    void left() {
        remember(getLocation());
        connected = false;
        for (var bar : List.copyOf(getBossBars())) hideBossBar(bar);
    }

    public static net.minecraft.server.level.ServerPlayer handle(NPlayer p) { return Net.handle(p); }

    // --- Messages between plugins and mods or proxies. ---
    private final java.util.Set<String> channels = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public void addChannel(String c) { if (channels.add(c)) new org.bukkit.event.player.PlayerRegisterChannelEvent(this, c).callEvent(); }
    public void removeChannel(String c) { if (channels.remove(c)) new org.bukkit.event.player.PlayerUnregisterChannelEvent(this, c).callEvent(); }
    @Override public java.util.Set<String> getListeningPluginChannels() { return java.util.Set.copyOf(channels); }
    @Override public void sendPluginMessage(org.bukkit.plugin.Plugin from, String channel, byte[] data) {
        super.sendPluginMessage(from, channel, data);
        if (channels.contains(channel)) Host.cast("p.payload", getUniqueId().toString(), channel, data);
    }
}
