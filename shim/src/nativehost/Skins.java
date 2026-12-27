package nativehost;

import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** Skins given by plugins. The server only knows the one a player came with, so the player lists it sends are changed on their way out. */
public final class Skins {
    private static final int RESPAWN = 85, ABILITIES = 66, EXPERIENCE = 106, HEALTH = 107, HELD_SLOT = 108, EFFECT = 136, GAME_EVENT = 40;
    private static final Map<UUID, ProfileProperty> SET = new ConcurrentHashMap<>();
    private Skins() {}

    static boolean any() { return !SET.isEmpty(); }
    public static ProfileProperty of(Player p) { return SET.get(p.getUniqueId()); }
    /** The skin others see from the next time the player is shown to them. Without a value: the one the player came with. */
    public static void set(Player p, String value, String signature) {
        if (value == null) SET.remove(p.getUniqueId());
        else SET.put(p.getUniqueId(), new ProfileProperty("textures", value, signature));
        Net.check();
    }
    static void left(UUID who) { SET.remove(who); }

    /** A packet to a client, with the skins set here. */
    static byte[] change(byte[] packet) {
        if (packet.length == 0 || packet[0] != Wire.INFO) return packet;
        Wire w = new Wire(io.netty.buffer.Unpooled.wrappedBuffer(packet));
        w.v();
        byte[] out = Wire.profiles(w, SET::get);
        return out == null ? packet : out;
    }

    /** Shows a player its own new skin: the client only takes it with a new body, so everything it knew of the old one is sent again. */
    public static void refresh(Player p) {
        if (!p.isOnline()) return;
        UUID id = p.getUniqueId();
        ProfileProperty skin = of(p);
        Packets.send(p, new Wire(Wire.INFO_REMOVE).v(1).uuid(id).done());
        Wire w = new Wire(Wire.INFO).u(1 | 4 | 8 | 16 | 32).v(1).uuid(id).str(p.getName()).v(skin == null ? 0 : 1);
        if (skin != null) { w.str("textures").str(skin.getValue()).flag(skin.getSignature() != null); if (skin.getSignature() != null) w.str(skin.getSignature()); }
        Packets.send(p, w.v(p.getGameMode().getValue()).flag(true).v(p.getPing()).maybe(((NPlayer) p).listName()).done());
        int dimension = switch (p.getWorld().getEnvironment()) { case NETHER -> 3; case THE_END -> 2; default -> 0; };
        Packets.send(p, new Wire(RESPAWN).v(dimension).str(((NWorld) p.getWorld()).dimension.toString()).v(p.getGameMode().getValue()).v(0)
            .flag(p.getWorld().getWorldType() == org.bukkit.WorldType.FLAT).flag(false).v(0).v(p.getWorld().getSeaLevel()).u(3).done());
        Wire event = new Wire(GAME_EVENT).u(13);
        event.b.writeFloat(0);
        Packets.send(p, event.done());
        boolean creative = p.getGameMode() == org.bukkit.GameMode.CREATIVE;
        Wire abilities = new Wire(ABILITIES).u((p.isInvulnerable() || creative ? 1 : 0) | (p.isFlying() ? 2 : 0) | (p.getAllowFlight() ? 4 : 0) | (creative ? 8 : 0));
        abilities.b.writeFloat(p.getFlySpeed() / 2).writeFloat(p.getWalkSpeed() / 2);
        Packets.send(p, abilities.done());
        Packets.send(p, new Wire(HELD_SLOT).v(p.getInventory().getHeldItemSlot()).done());
        Wire health = new Wire(HEALTH);
        health.b.writeFloat((float) p.getHealth());
        health.v(p.getFoodLevel()).b.writeFloat(p.getSaturation());
        Packets.send(p, health.done());
        Wire experience = new Wire(EXPERIENCE);
        experience.b.writeFloat(p.getExp());
        Packets.send(p, experience.v(p.getLevel()).v(p.getTotalExperience()).done());
        for (var e : p.getActivePotionEffects())
            Packets.send(p, new Wire(EFFECT).v(p.getEntityId()).v(e.getType().getId() - 1).v(e.getAmplifier()).v(e.getDuration())
                .u((e.isAmbient() ? 1 : 0) | (e.hasParticles() ? 2 : 0) | (e.hasIcon() ? 4 : 0)).done());
        ((NPlayer) p).putBack();
        p.updateInventory();
    }
}
