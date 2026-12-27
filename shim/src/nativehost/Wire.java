package nativehost;

import io.netty.buffer.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;

/** A packet of the game read or written field by field. */
public final class Wire {
    public static final int INFO_REMOVE = 71, INFO = 72, RESET_SCORE = 81, DISPLAY = 101, OBJECTIVE = 109, TEAM = 112, SCORE = 113, HEADER = 126;
    public final ByteBuf b;
    public Wire(ByteBuf b) { this.b = b; }
    public Wire(int id) { this(Unpooled.buffer()); v(id); }

    public Wire v(int v) { while ((v & ~127) != 0) { b.writeByte(v & 127 | 128); v >>>= 7; } b.writeByte(v); return this; }
    public Wire u(int v) { b.writeByte(v); return this; }
    public Wire flag(boolean v) { b.writeBoolean(v); return this; }
    public Wire str(String s) { byte[] x = s.getBytes(StandardCharsets.UTF_8); v(x.length); b.writeBytes(x); return this; }
    public Wire uuid(UUID u) { b.writeLong(u.getMostSignificantBits()).writeLong(u.getLeastSignificantBits()); return this; }
    public Wire text(Component c) { Packets.writeText(b, c); return this; }
    public Wire maybe(Component c) { flag(c != null); return c == null ? this : text(c); }
    public Wire names(Collection<String> l) { v(l.size()); l.forEach(this::str); return this; }
    public Wire copy(ByteBuf from, int start) { b.writeBytes(from, start, from.readerIndex() - start); return this; }
    public byte[] done() { return ByteBufUtil.getBytes(b); }

    public int v() { return Packets.readInt(b); }
    public String str() { return b.readCharSequence(v(), StandardCharsets.UTF_8).toString(); }
    public UUID uuid() { return new UUID(b.readLong(), b.readLong()); }
    public List<String> names() { int n = v(); List<String> l = new ArrayList<>(); while (n-- > 0) l.add(str()); return l; }
    /** Goes past a text without reading it. */
    public void skipText() { skip(b.readByte()); }
    private void skip(int type) {
        switch (type) {
            case 0 -> {}
            case 1 -> b.skipBytes(1);
            case 2 -> b.skipBytes(2);
            case 3, 5 -> b.skipBytes(4);
            case 4, 6 -> b.skipBytes(8);
            case 7 -> b.skipBytes(b.readInt());
            case 8 -> b.skipBytes(b.readUnsignedShort());
            case 9 -> { int t = b.readByte(); for (int n = b.readInt(); n > 0; n--) skip(t); }
            case 10 -> { for (int t; (t = b.readByte()) != 0; ) { b.skipBytes(b.readUnsignedShort()); skip(t); } }
            case 11 -> b.skipBytes(b.readInt() * 4);
            case 12 -> b.skipBytes(b.readInt() * 8);
            default -> throw new IllegalArgumentException("tag " + type);
        }
    }

    /** What to do with one player of the list: null to leave it as it is, or the bytes to put after its chat keys. */
    public interface Each { Wire see(int actions, UUID who, String name, Fields f); }
    public static final class Fields {
        /** Where the parts start: properties of the profile, what follows them, what follows the chat keys, the shown name and its end. */
        public int properties, afterProperties, afterChat, nameAt, nameEnd;
        public int mode, ping, order;
        public boolean listed, hat;
        public ByteBuf from;
    }
    /** Reads the list, whose id has been read. Answer: the packet to send instead, or null. */
    public static byte[] entries(Wire w, Each each) {
        ByteBuf b = w.b;
        int actions = b.readUnsignedByte(), n = w.v();
        Wire out = new Wire(Wire.INFO).u(actions).v(n);
        boolean changed = false;
        while (n-- > 0) {
            int start = b.readerIndex();
            UUID who = w.uuid();
            String name = null;
            Fields f = new Fields();
            f.from = b;
            if ((actions & 1) != 0) {
                name = w.str();
                f.properties = b.readerIndex();
                for (int k = w.v(); k > 0; k--) { w.str(); w.str(); if (b.readBoolean()) w.str(); }
                f.afterProperties = b.readerIndex();
            }
            if ((actions & 2) != 0 && b.readBoolean()) { b.skipBytes(24); b.skipBytes(w.v()); b.skipBytes(w.v()); }
            f.afterChat = b.readerIndex();
            if ((actions & 4) != 0) f.mode = w.v();
            if ((actions & 8) != 0) f.listed = b.readBoolean();
            if ((actions & 16) != 0) f.ping = w.v();
            f.nameAt = b.readerIndex();
            if ((actions & 32) != 0 && b.readBoolean()) w.skipText();
            f.nameEnd = b.readerIndex();
            if ((actions & 64) != 0) f.order = w.v();
            if ((actions & 128) != 0) f.hat = b.readBoolean();
            Wire tail = each.see(actions, who, name, f);
            if (tail == null) out.copy(b, start);
            else { changed = true; out.b.writeBytes(b, start, f.afterChat - start).writeBytes(tail.b); }
        }
        return changed ? out.done() : null;
    }

    /** The player list, whose id has been read, with other skins. Answer: the packet to send instead, or null when nothing changes. */
    static byte[] profiles(Wire w, java.util.function.Function<UUID, com.destroystokyo.paper.profile.ProfileProperty> skins) {
        ByteBuf b = w.b, out = Unpooled.buffer();
        int start = b.readerIndex();
        if ((b.getUnsignedByte(start) & 1) == 0) return null;
        out.writeByte(INFO);
        int[] copied = {start};
        entries(w, (actions, who, name, f) -> {
            var skin = skins.apply(who);
            if (skin == null) return null;
            out.writeBytes(b, copied[0], f.properties - copied[0]);
            Wire x = new Wire(out).v(1).str("textures").str(skin.getValue()).flag(skin.getSignature() != null);
            if (skin.getSignature() != null) x.str(skin.getSignature());
            copied[0] = f.afterProperties;
            return null;
        });
        if (copied[0] == start) return null;
        return ByteBufUtil.getBytes(out.writeBytes(b, copied[0], b.readerIndex() - copied[0]));
    }
}
