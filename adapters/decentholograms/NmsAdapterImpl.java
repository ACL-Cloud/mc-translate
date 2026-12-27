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
        static Location location(DecentPosition p) { return new Location(null,p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getPitch()); }
        byte[] add(EntityType type,DecentPosition pos) { return Packets.add(id,uuid,type,location(pos),pos.getYaw(),0,null); }
        byte[] sync(DecentPosition pos) { return Packets.sync(id,location(pos),pos.getYaw(),false); }
        Packets.Meta meta() { return new Packets.Meta(id).bool(5,true).bool(4,true); }
        /** What the original shows its lines with: 1 small, 8 without plate, 16 without a body to click. */
        Packets.Meta stand(int look) { return new Packets.Meta(id).bits(0,32).bool(5,true).bits(15,8|look); }
        public void hide(Player player) { Packets.send(player,Packets.remove(id)); }
    }
    private static class Click extends Part implements NmsClickableHologramRenderer {
        public void display(Player p,DecentPosition pos) { Packets.bundle(p,List.of(add(EntityType.ARMOR_STAND,pos),stand(0).build())); }
        public void move(Player p,DecentPosition pos) { Packets.send(p,sync(pos)); }
        public int getEntityId() { return id; }
    }
    private abstract static class Line<T> extends Part implements NmsHologramRenderer<T> {
        final double down;
        Line(double down) { this.down = down; }
        abstract List<byte[]> show(T value,DecentPosition at);
        abstract byte[] content(T value);
        public int[] getEntityIds() { return new int[]{id}; }
        public void display(Player p,NmsHologramPartData<T> d) { Packets.bundle(p,show(d.getContent(),d.getPosition())); }
        public void updateContent(Player p,NmsHologramPartData<T> d) { Packets.send(p,content(d.getContent())); }
        public void move(Player p,NmsHologramPartData<T> d) { Packets.send(p,sync(d.getPosition().subtractY(down))); }
    }
    private static final class Label extends Line<String> implements NmsTextHologramRenderer {
        Label() { super(.5); }
        List<byte[]> show(String value,DecentPosition at) { return List.of(add(EntityType.ARMOR_STAND,at.subtractY(down)),name(stand(17),value)); }
        byte[] content(String value) { return name(new Packets.Meta(id),value); }
        private static byte[] name(Packets.Meta m,String value) { return m.optional(2,value == null ? null : text(value)).bool(3,value != null && !value.isEmpty()).build(); }
        public double getHeight(NmsHologramPartData<String> d) { return .25; }
    }
    private static final class Icon extends Line<ItemStack> implements NmsIconHologramRenderer {
        final int item = Packets.nextId();
        Icon() { super(.55); }
        List<byte[]> show(ItemStack value,DecentPosition at) {
            return List.of(add(EntityType.ARMOR_STAND,at.subtractY(down)),stand(17).build(),
                Packets.add(item,UUID.randomUUID(),EntityType.ITEM,location(at),0,0,null),content(value),Packets.passengers(id,item));
        }
        byte[] content(ItemStack value) { return new Packets.Meta(item).item(8,value).build(); }
        public int[] getEntityIds() { return new int[]{id,item}; }
        public void hide(Player player) { Packets.bundle(player,java.util.List.of(Packets.passengers(id,-1),Packets.remove(id,item))); }
        public double getHeight(NmsHologramPartData<ItemStack> d) { return .5; }
    }
    private static final class Head extends Line<ItemStack> implements NmsSmallHeadHologramRenderer {
        final boolean small;
        Head(boolean small) { super(small ? 1.1875 : 2); this.small = small; }
        List<byte[]> show(ItemStack value,DecentPosition at) { return List.of(add(EntityType.ARMOR_STAND,at.subtractY(down)),stand(small ? 17 : 16).build(),content(value)); }
        byte[] content(ItemStack value) { return Packets.equipment(id,Map.of(5,value)); }
        public double getHeight(NmsHologramPartData<ItemStack> d) { return small ? .5 : .7; }
    }
    private static final class Mob extends Line<EntityType> implements NmsEntityHologramRenderer {
        Mob() { super(.25); }
        List<byte[]> show(EntityType value,DecentPosition at) { return List.of(add(value,at.subtractY(down)),content(value)); }
        byte[] content(EntityType value) { return meta().build(); }
        public void updateContent(Player p,NmsHologramPartData<EntityType> d) { hide(p); display(p,d); }
        public void move(Player p,NmsHologramPartData<EntityType> d) { updateContent(p,d); }
        public double getHeight(NmsHologramPartData<EntityType> d) { return org.mockbukkit.mockbukkit.entity.data.EntityDataRegistry.loadEntityData(d.getContent()).getHeight(org.mockbukkit.mockbukkit.entity.data.EntitySubType.DEFAULT,org.mockbukkit.mockbukkit.entity.data.EntityState.DEFAULT); }
    }
    public NmsTextHologramRenderer createTextRenderer() { return new Label(); }
    public NmsIconHologramRenderer createIconRenderer() { return new Icon(); }
    public NmsHeadHologramRenderer createHeadRenderer() { return new Head(false); }
    public NmsSmallHeadHologramRenderer createSmallHeadRenderer() { return new Head(true); }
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
