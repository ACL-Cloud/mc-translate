package nativehost;

import static nativehost.Convert.*;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Server events turned into Bukkit events. The class list is also the list of supported events. */
public final class Events {
    /** Wire name of each supported event. PlayerEvent subclasses not listed here are refused by the translator. */
    static final Map<String, List<Class<? extends Event>>> SUPPORTED = new LinkedHashMap<>();

    static {
        SUPPORTED.put("join", List.of(PlayerJoinEvent.class));
        SUPPORTED.put("quit", List.of(PlayerQuitEvent.class));
        SUPPORTED.put("chat", List.of(AsyncPlayerChatEvent.class, AsyncChatEvent.class));
        SUPPORTED.put("command", List.of(PlayerCommandPreprocessEvent.class));
        SUPPORTED.put("break", List.of(BlockBreakEvent.class));
        SUPPORTED.put("place", List.of(BlockPlaceEvent.class));
        SUPPORTED.put("teleport", List.of(PlayerTeleportEvent.class));
        SUPPORTED.put("move", List.of(PlayerMoveEvent.class));
        SUPPORTED.put("interact", List.of(PlayerInteractEvent.class));
        SUPPORTED.put("damage", List.of(EntityDamageEvent.class));
        SUPPORTED.put("death", List.of(PlayerDeathEvent.class));
        SUPPORTED.put("respawn", List.of(PlayerRespawnEvent.class));
        SUPPORTED.put("click", List.of(InventoryClickEvent.class));
        SUPPORTED.put("close", List.of(InventoryCloseEvent.class));
        SUPPORTED.put("console", List.of(ServerCommandEvent.class));
    }

    private Events() {}

    static boolean used(Class<? extends Event> c) {
        try {
            return ((HandlerList) c.getMethod("getHandlerList").invoke(null)).getRegisteredListeners().length > 0;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    static List<Object> wanted() {
        List<Object> out = new ArrayList<>();
        for (var e : SUPPORTED.entrySet()) if (e.getValue().stream().anyMatch(Events::used)) out.add(e.getKey());
        return out;
    }

    private static void fire(Event e) { Host.server.getPluginManager().callEvent(e); }

    static Object handle(String name, List<Object> a) {
        NServer s = Host.server;
        switch (name) {
            case "join" -> {
                NPlayer p = Main.arrive(list(a.get(0)));
                PlayerJoinEvent e = new PlayerJoinEvent(p, a.get(1) == null ? null : text(a.get(1)));
                fire(e);
                return e.joinMessage() == null ? null : json(e.joinMessage());
            }
            case "quit" -> {
                NPlayer p = (NPlayer) s.getPlayer(UUID.fromString((String) a.get(0)));
                if (p == null) return a.get(1);
                PlayerQuitEvent e = new PlayerQuitEvent(p, a.get(1) == null ? null : text(a.get(1)), PlayerQuitEvent.QuitReason.DISCONNECTED);
                fire(e);
                Main.leave(p);
                Net.left(p.getUniqueId());
                return e.quitMessage() == null ? null : json(e.quitMessage());
            }
            case "chat" -> { return chat(s.player(a.get(0)), (String) a.get(1)); }
            case "command" -> {
                PlayerCommandPreprocessEvent e = new PlayerCommandPreprocessEvent(s.player(a.get(0)), (String) a.get(1), new HashSet<>(s.getOnlinePlayers()));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getMessage());
            }
            case "break" -> {
                BlockBreakEvent e = new BlockBreakEvent(block(a, 1), s.player(a.get(0)));
                e.setExpToDrop(i(a.get(5)));
                e.setDropItems(b(a.get(6)));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getExpToDrop(), e.isDropItems());
            }
            case "place" -> {
                NPlayer p = s.player(a.get(0));
                NBlock at = block(a, 1);
                BlockPlaceEvent e = new BlockPlaceEvent(new Placed(at, (String) a.get(5)), at.getState(), at, p.getInventory().getItemInMainHand(), p, true, EquipmentSlot.HAND);
                fire(e);
                return Arrays.asList(e.isCancelled() || !e.canBuild());
            }
            case "teleport", "move" -> {
                NPlayer p = s.player(a.get(0));
                Location from = place(a.get(1)), to = place(a.get(2));
                PlayerMoveEvent e = name.equals("move") ? new PlayerMoveEvent(p, from, to)
                    : new PlayerTeleportEvent(p, from, to, PlayerTeleportEvent.TeleportCause.valueOf((String) a.get(3)));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getTo().equals(to) ? null : place(e.getTo()));
            }
            case "interact" -> {
                NPlayer p = s.player(a.get(0));
                Block at = a.get(3) == null ? null : block(a, 2);
                EquipmentSlot hand = b(a.get(7)) ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
                PlayerInteractEvent e = new PlayerInteractEvent(p, Action.valueOf((String) a.get(1)), p.getInventory().getItem(hand), at,
                    a.get(6) == null ? BlockFace.SELF : BlockFace.valueOf((String) a.get(6)), hand);
                fire(e);
                return e.useInteractedBlock() == Event.Result.DENY || e.useItemInHand() == Event.Result.DENY && at == null;
            }
            case "damage" -> {
                NPlayer p = s.player(a.get(0));
                EntityDamageEvent.DamageCause cause;
                try { cause = EntityDamageEvent.DamageCause.valueOf((String) a.get(1)); } catch (IllegalArgumentException x) { cause = EntityDamageEvent.DamageCause.CUSTOM; }
                EntityDamageEvent e = new EntityDamageEvent(p, cause, d(a.get(2)));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getFinalDamage());
            }
            case "death" -> {
                NPlayer p = s.player(a.get(0));
                PlayerDeathEvent e = new PlayerDeathEvent(p, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build(), new ArrayList<>(), i(a.get(2)), text(a.get(1)), true);
                var before = e.deathMessage();
                e.setKeepInventory(b(a.get(3)));
                fire(e);
                return Arrays.asList(e.isCancelled(), Objects.equals(before, e.deathMessage()) ? (Object) false : e.deathMessage() == null ? null : json(e.deathMessage()), e.getDroppedExp(), e.getKeepInventory());
            }
            case "respawn" -> {
                Location at = place(a.get(1));
                PlayerRespawnEvent e = new PlayerRespawnEvent(s.player(a.get(0)), at, false);
                fire(e);
                return e.getRespawnLocation().equals(at) ? null : place(e.getRespawnLocation());
            }
            case "click" -> {
                return Menus.click(s.player(a.get(0)), (String) a.get(1), i(a.get(2)), i(a.get(3)));
            }
            case "close" -> {
                NPlayer p = s.player(a.get(0));
                if (p != null && p.menu != null) Menus.close(p, false);
                return null;
            }
            case "console" -> {
                ServerCommandEvent e = new ServerCommandEvent(s.getConsoleSender(), (String) a.get(0));
                fire(e);
                return Arrays.asList(e.isCancelled(), e.getCommand());
            }
            default -> throw new IllegalArgumentException("unknown event " + name);
        }
    }

    private static NBlock block(List<Object> a, int at) {
        return new org.bukkit.craftbukkit.block.CraftBlock((NWorld) Host.server.getWorld((String) a.get(at)), i(a.get(at + 1)), i(a.get(at + 2)), i(a.get(at + 3)));
    }

    /** The block of a place event: the server has not written it yet, plugins must see the new type. */
    private static final class Placed extends org.mockbukkit.mockbukkit.block.BlockMock {
        private final NBlock at;
        Placed(NBlock at, String state) {
            super(java.util.Objects.requireNonNullElse(Material.matchMaterial(state), Material.AIR), at.getLocation());
            this.at = at;
        }
        @Override public Location getLocation() { return at.getLocation(); }
        @Override public boolean equals(Object o) { return at.equals(o); }
        @Override public int hashCode() { return at.hashCode(); }
    }

    /** null: refused. [message, null]: normal chat. [message, texts by player, console text]: format made by a plugin. */
    private static Object chat(NPlayer p, String message) {
        NServer s = Host.server;
        ChatRenderer renderer = ChatRenderer.defaultRenderer();
        boolean custom = false, cancelled = false;
        if (used(AsyncPlayerChatEvent.class)) {
            AsyncPlayerChatEvent e = new AsyncPlayerChatEvent(false, p, message, new HashSet<Player>(s.getOnlinePlayers()));
            String format = e.getFormat();
            fire(e);
            cancelled = e.isCancelled();
            message = e.getMessage();
            if (!e.getFormat().equals(format)) {
                custom = true;
                Component c = LegacyComponentSerializer.legacySection().deserialize(String.format(e.getFormat(), p.getDisplayName(), message));
                renderer = (src, name, msg, viewer) -> c;
            }
        }
        Component body = Component.text(message);
        if (used(AsyncChatEvent.class)) {
            Set<Audience> viewers = new HashSet<>(s.getOnlinePlayers());
            viewers.add(s.getConsoleSender());
            AsyncChatEvent e = new AsyncChatEvent(false, p, viewers, renderer, body, body, new Unsigned(p.getUniqueId(), message));
            e.setCancelled(cancelled);
            fire(e);
            cancelled = e.isCancelled();
            if (e.renderer() != renderer) custom = true;
            renderer = e.renderer();
            if (!e.message().equals(body)) {
                body = e.message();
                String plain = PlainTextComponentSerializer.plainText().serialize(body);
                if (!Component.text(plain).equals(body)) custom = true;
                message = plain;
            }
        }
        if (cancelled) return null;
        if (!custom) return Arrays.asList(message, null, null);
        List<Object> texts = new ArrayList<>();
        for (Player v : s.getOnlinePlayers()) texts.add(List.of(v.getUniqueId().toString(), json(renderer.render(p, p.displayName(), body, v))));
        return Arrays.asList(message, texts, json(renderer.render(p, p.displayName(), body, s.getConsoleSender())));
    }

    private record Unsigned(UUID who, String message) implements net.kyori.adventure.chat.SignedMessage {
        @Override public java.time.Instant timestamp() { return java.time.Instant.now(); }
        @Override public long salt() { return 0; }
        @Override public Signature signature() { return null; }
        @Override public Component unsignedContent() { return null; }
        @Override public net.kyori.adventure.identity.Identity identity() { return net.kyori.adventure.identity.Identity.identity(who); }
    }
}
