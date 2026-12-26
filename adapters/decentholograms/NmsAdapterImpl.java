package eu.decentsoftware.holograms.nms.v26_2;

import eu.decentsoftware.holograms.nms.api.*;
import eu.decentsoftware.holograms.nms.api.event.*;
import eu.decentsoftware.holograms.nms.api.display.*;
import eu.decentsoftware.holograms.nms.api.render.NmsPreparedRender;
import eu.decentsoftware.holograms.nms.api.renderer.*;
import eu.decentsoftware.holograms.platform.api.data.*;
import eu.decentsoftware.holograms.platform.api.data.display.*;
import eu.decentsoftware.holograms.shared.DecentPosition;
import java.util.*;
import nativehost.Blocks;
import nativehost.Packets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import static eu.decentsoftware.holograms.platform.api.render.metadata.BuiltInMetadataKeys.*;

public final class NmsAdapterImpl implements NmsAdapter, NmsHologramRendererFactory, NmsDisplayRendererFactory {
    public NmsHologramRendererFactory getHologramComponentFactory() { return this; }
    public NmsDisplayRendererFactory getDisplayRendererFactory() { return this; }
    public void registerPacketListener(Player p,NmsPacketListener listener) {
        Packets.clicks(p,"decentholograms",(id,left) -> {
            var action = NmsEntityInteractAction.values()[(p.isSneaking() ? 2 : 0) + (left ? 0 : 1)];
            listener.onEntityInteract(new NmsEntityInteractEvent(p,id,action));
        });
    }
    public void unregisterPacketListener(Player p) {
        if (p.isOnline()) Packets.clicks(p,"decentholograms",null);
    }
    private static Component text(String value) {
        return LegacyComponentSerializer.legacySection().deserialize(org.bukkit.ChatColor.translateAlternateColorCodes('&',value));
    }
    private static class Part {
        final int id = Packets.nextId();
        final UUID uuid = UUID.randomUUID();
        Location location(DecentPosition p) { return new Location(null,p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getPitch()); }
        byte[] add(EntityType type,DecentPosition pos) { return Packets.add(id,uuid,type,location(pos),pos.getYaw(),0,null); }
        byte[] sync(DecentPosition pos) { return Packets.sync(id,location(pos),pos.getYaw(),false); }
        Packets.Meta meta() { return new Packets.Meta(id).bool(5,true).bool(4,true); }
        public void hide(Player player) { Packets.send(player,Packets.remove(id)); }
    }
    private static class Click extends Part implements NmsClickableHologramRenderer {
        public void display(Player p,DecentPosition pos) {
            Packets.bundle(p,List.of(add(EntityType.INTERACTION,pos),meta().decimal(8,1).decimal(9,.35f).build()));
        }
        public void move(Player p,DecentPosition pos) { Packets.send(p,sync(pos)); }
        public int getEntityId() { return id; }
    }
    private abstract static class Line<T> extends Part implements NmsHologramRenderer<T> {
        abstract EntityType type(T value);
        public int[] getEntityIds() { return new int[]{id}; }
        abstract byte[] data(T value);
        public void display(Player p,NmsHologramPartData<T> d) {
            T value = d.getContent();
            Packets.bundle(p,List.of(add(type(value),d.getPosition()),data(value)));
        }
        public void updateContent(Player p,NmsHologramPartData<T> d) { Packets.send(p,data(d.getContent())); }
        public void move(Player p,NmsHologramPartData<T> d) { Packets.send(p,sync(d.getPosition())); }
        public double getHeight(NmsHologramPartData<T> d) { return .25; }
    }
    private static final class Label extends Line<String> implements NmsTextHologramRenderer {
        EntityType type(String value) { return EntityType.TEXT_DISPLAY; }
        byte[] data(String value) { return meta().bits(15,3).component(23,text(value)).integer(24,2048).integer(25,0).build(); }
    }
    private static class Icon extends Line<ItemStack> implements NmsIconHologramRenderer {
        final float scale;
        Icon(float scale) { this.scale = scale; }
        EntityType type(ItemStack value) { return EntityType.ITEM_DISPLAY; }
        byte[] data(ItemStack value) { return meta().item(23,value).bits(24,8).vector(12,scale,scale,scale).build(); }
        public double getHeight(NmsHologramPartData<ItemStack> d) { return scale; }
    }
    private static final class Head extends Icon implements NmsSmallHeadHologramRenderer {
        Head(float scale) { super(scale); }
    }
    private static final class Mob extends Line<EntityType> implements NmsEntityHologramRenderer {
        EntityType type(EntityType value) { return value; }
        byte[] data(EntityType value) { return meta().build(); }
        public void updateContent(Player p,NmsHologramPartData<EntityType> d) { hide(p); display(p,d); }
        public double getHeight(NmsHologramPartData<EntityType> d) { return 1.8; }
    }
    public NmsTextHologramRenderer createTextRenderer() { return new Label(); }
    public NmsIconHologramRenderer createIconRenderer() { return new Icon(.5f); }
    public NmsHeadHologramRenderer createHeadRenderer() { return new Head(.625f); }
    public NmsSmallHeadHologramRenderer createSmallHeadRenderer() { return new Head(.3125f); }
    public NmsEntityHologramRenderer createEntityRenderer() { return new Mob(); }
    public NmsClickableHologramRenderer createClickableRenderer() { return new Click(); }

    private abstract static class Screen<T> extends Part implements eu.decentsoftware.holograms.nms.api.display.NmsDisplayRenderer<T> {
        final EntityType type;
        Screen(EntityType type) { this.type = type; }
        abstract void content(Packets.Meta m,T value);
        public NmsPreparedRender spawn(NmsSpawnDisplayData<T> d) {
            var m = meta();
            content(m,d.getContent());
            properties(m,d.getMetadata());
            var packets = List.of(add(type,d.getPosition()),m.build());
            return p -> Packets.bundle(p,packets);
        }
        public NmsPreparedRender despawn() { return this::hide; }
        public NmsPreparedRender move(NmsMoveDisplayData d) { return send(sync(d.getPosition())); }
        public NmsPreparedRender updateContent(NmsUpdateDisplayContentData<T> d) {
            var m = new Packets.Meta(id);
            content(m,d.getContent());
            return send(m.build());
        }
        public NmsPreparedRender updateMetadata(NmsUpdateDisplayMetadataData d) {
            var m = new Packets.Meta(id);
            properties(m,d.getMetadata());
            return send(m.build());
        }
        private NmsPreparedRender send(byte[] b) { return p -> Packets.send(p,b); }
        private void properties(Packets.Meta m,List<NmsDisplayMetadata<?>> entries) {
            for (var entry : entries) {
                var key = entry.getKey();
                Object value = entry.getValue();
                if (value instanceof DecentVector3f v) m.vector(key.equals(SCALE) ? 12 : 11,v.getX(),v.getY(),v.getZ());
                else if (value instanceof DisplayBillboardConstraints b) m.bits(15,b.ordinal());
                else if (key.equals(BRIGHTNESS)) m.integer(16,value instanceof DisplayBrightness b ? b.getBlockLight()<<4 | b.getSkyLight()<<20 : -1);
                else if (key.equals(SHADOW_RADIUS)) m.decimal(18,(float)value);
                else if (key.equals(SHADOW_STRENGTH)) m.decimal(19,(float)value);
                else if (key.equals(GLOWING)) m.bits(0,Boolean.TRUE.equals(value) ? 64 : 0);
                else if (key.equals(GLOW_COLOR_OVERRIDE)) m.integer(22,value instanceof DecentColor c ? c.asRGB() : -1);
                else if (key.equals(TEXT_DISPLAY_BACKGROUND)) m.integer(25,value instanceof DecentColor c ? c.asARGB() : 0);
                else if (key.equals(TEXT_DISPLAY_OPACITY)) m.bits(26,(int)value);
                else if (key.equals(TEXT_LINE_WIDTH)) m.integer(24,(int)value);
                else if (value instanceof TextDisplayProperties t)
                    m.bits(27,(t.hasShadow()?1:0) | (t.isSeeThrough()?2:0) | (t.getAlignment().ordinal()<<3));
                else if (value instanceof ItemDisplayType i) m.bits(24,i.ordinal());
            }
        }
    }
    private static final class Text extends Screen<List<String>> implements NmsTextDisplayRenderer {
        Text() { super(EntityType.TEXT_DISPLAY); }
        void content(Packets.Meta m,List<String> lines) { m.component(23,text(String.join("\n",lines))); }
    }
    private static final class Item extends Screen<ItemStack> implements NmsItemDisplayRenderer {
        Item() { super(EntityType.ITEM_DISPLAY); }
        void content(Packets.Meta m,ItemStack item) { m.item(23,item); }
    }
    private static final class Block extends Screen<Material> implements NmsBlockDisplayRenderer {
        Block() { super(EntityType.BLOCK_DISPLAY); }
        void content(Packets.Meta m,Material block) { m.block(23,Blocks.id(block.createBlockData().getAsString())); }
    }
    public NmsTextDisplayRenderer createTextDisplayRenderer() { return new Text(); }
    public NmsBlockDisplayRenderer createBlockDisplayRenderer() { return new Block(); }
    public NmsItemDisplayRenderer createItemDisplayRenderer() { return new Item(); }
}
