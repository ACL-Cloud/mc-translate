package com.loohp.interactivechat.nms;

import com.comphenix.protocol.PacketType.Play.Server;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import com.loohp.interactivechat.libs.com.google.gson.Gson;
import com.loohp.interactivechat.libs.net.kyori.adventure.key.Key;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.DataComponentValue;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.gson.GsonDataComponentValue;
import com.loohp.interactivechat.libs.net.querz.nbt.io.*;
import com.loohp.interactivechat.objectholders.*;
import com.loohp.interactivechat.utils.InteractiveChatComponentSerializer;
import com.mojang.brigadier.suggestion.Suggestions;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import nativehost.Packets;
import nativehost.Wire;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.text.format.NamedTextColor;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.map.*;
import org.mockbukkit.mockbukkit.inventory.data.*;
import org.mockbukkit.mockbukkit.map.*;

@SuppressWarnings({"unchecked","deprecation","removal"})
public final class V26_4_1 extends NMSWrapper {
    private static final Gson JSON = new Gson();
    private static final GsonComponentSerializer TEXT = GsonComponentSerializer.gson();

    private static Component plugin(net.kyori.adventure.text.Component c) {
        return InteractiveChatComponentSerializer.gson().deserialize(TEXT.serialize(c));
    }
    private static net.kyori.adventure.text.Component nativeText(Component c) {
        return c == null ? net.kyori.adventure.text.Component.empty() : TEXT.deserialize(InteractiveChatComponentSerializer.gson().serialize(c));
    }
    public Object deserializeChatComponent(String json) { return WrappedChatComponent.fromJson(json).getHandle(); }
    public String serializeChatComponent(Object o, Player viewer) {
        if (o instanceof Component c) return InteractiveChatComponentSerializer.gson().serialize(c);
        if (o instanceof WrappedChatComponent c) return c.getJson();
        return WrappedChatComponent.fromHandle(o).getJson();
    }
    public boolean getColorSettingsFromClientInformationPacket(PacketContainer p) {
        return !Boolean.FALSE.equals(p.getBooleans().readSafely(0));
    }
    public CommandSuggestion<?> readCommandSuggestionPacket(PacketContainer p) {
        return CommandSuggestion.of(p.getIntegers().read(0), p.getSpecificModifier(Suggestions.class).read(0));
    }
    public PacketContainer createCommandSuggestionPacket(int id, Object value) {
        var p = new PacketContainer(Server.TAB_COMPLETE);
        p.getIntegers().write(0,id);
        p.getSpecificModifier(Suggestions.class).write(0,(Suggestions)value);
        return p;
    }
    public boolean isCustomTabCompletionSupported() { return true; }
    public PacketContainer createCustomTabCompletionPacket(CustomTabCompletionAction action, List<String> names) {
        var p = new PacketContainer(Server.CUSTOM_CHAT_COMPLETIONS);
        p.getIntegers().write(0,action == CustomTabCompletionAction.ADD ? 0 : 1);
        p.getModifier().withType(List.class).write(0,List.copyOf(names));
        return p;
    }

    public ItemStack toBukkitCopy(Object item) { return item instanceof ItemStack s ? s.clone() : ItemStack.empty(); }
    public Object toNMSCopy(ItemStack item) { return toBukkitCopy(item); }
    public String getItemStackTranslationKey(ItemStack s) { return s.getType().isItem() ? s.getType().getItemTranslationKey() : s.translationKey(); }
    public Component getItemStackDefaultName(ItemStack s) {
        var m = s.getItemMeta();
        if (m != null && m.hasItemName()) return plugin(m.itemName());
        String key = getItemStackTranslationKey(s);
        if (m instanceof PotionMeta potion) {
            var type = potion.getBasePotionType();
            String effect = type == null ? "empty" : type.getKey().getKey().replaceFirst("^(long|strong)_","");
            return Component.translatable(key+".effect."+(potion.hasCustomPotionName()?potion.getCustomPotionName():effect));
        }
        Component owner = getSkullOwner(s);
        return owner == null ? Component.translatable(key) : Component.translatable(key+".named",owner);
    }
    public Component getItemStackDisplayName(ItemStack s) {
        var m = s.getItemMeta();
        if (m != null && m.hasCustomName()) return plugin(m.customName());
        if (m instanceof BookMeta book && book.hasTitle()) return Component.text(book.getTitle());
        return getItemStackDefaultName(s);
    }
    public void setItemStackDisplayName(ItemStack s, Component c) {
        s.editMeta(m -> m.displayName(c == null ? null : nativeText(c)));
    }
    public List<Component> getItemStackLore(ItemStack s) {
        var m = s.getItemMeta();
        return m == null || !m.hasLore() ? List.of() : m.lore().stream().map(V26_4_1::plugin).toList();
    }
    public ChatColor getRarityColor(ItemStack s) {
        var color = s.effectiveName().color();
        if (color == NamedTextColor.LIGHT_PURPLE) return ChatColor.LIGHT_PURPLE;
        if (color == NamedTextColor.AQUA) return ChatColor.AQUA;
        if (color == NamedTextColor.YELLOW) return ChatColor.YELLOW;
        return ChatColor.WHITE;
    }
    public Component getSkullOwner(ItemStack s) {
        return s.getItemMeta() instanceof SkullMeta m && m.getOwner()!=null ? Component.text(m.getOwner()) : null;
    }
    public boolean isWearable(ItemStack s) {
        return switch (s.getType().getEquipmentSlot()) {
            case HEAD, CHEST, LEGS, FEET, BODY -> true;
            default -> false;
        };
    }
    public boolean hasBlockEntityTag(ItemStack s) {
        return s.getItemMeta() instanceof BlockStateMeta m && m.hasBlockState()
            || getNMSItemStackDataComponents(s).containsKey(Key.key("minecraft:block_entity_data"));
    }
    public NamedTag fromSNBT(String text) throws IOException { return new NamedTag("",SNBTUtil.fromSNBT(text)); }
    public ItemStack getItemFromNBTJson(String text) { return ItemData.load((Map<String,Object>)Snbt.parse(text)); }
    public String getNMSItemStackJson(ItemStack s) { return Snbt.format(ItemData.save(s)); }
    public Key getNMSItemStackNamespacedKey(ItemStack s) { return Key.key(s.getType().getKey().toString()); }
    public String getNMSItemStackTag(ItemStack s) {
        Object patch = ItemData.save(s).get("components");
        return patch == null ? null : Snbt.format(patch);
    }
    public Map<Key,DataComponentValue> getNMSItemStackDataComponents(ItemStack s) {
        Map<Key,DataComponentValue> out = new LinkedHashMap<>();
        if (ItemData.json(s).get("components") instanceof Map<?,?> patch) patch.forEach((k,v) -> {
            String name = k.toString();
            if (name.startsWith("!")) out.put(Key.key(name.substring(1)),DataComponentValue.removed());
            else out.put(Key.key(name),GsonDataComponentValue.gsonDataComponentValue(JSON.toJsonTree(v)));
        });
        return out;
    }
    public ItemStack getItemStackFromDataComponents(ItemStack s, Map<Key,DataComponentValue> data) {
        var root = new LinkedHashMap<>(ItemData.json(s));
        var patch = new LinkedHashMap<>((Map<String,Object>)root.getOrDefault("components",Map.of()));
        data.forEach((k,v) -> {
            String name = k.asString();
            patch.remove("!"+name);
            if (v instanceof DataComponentValue.Removed) {
                patch.remove(name);
                patch.put("!"+name,Map.of());
            } else if (v instanceof GsonDataComponentValue g) patch.put(name,g.element());
            else if (v instanceof DataComponentValue.TagSerializable t) patch.put(name,Snbt.parse(t.asBinaryTag().string()));
        });
        root.put("components",patch);
        return ItemData.fromJson(com.google.gson.JsonParser.parseString(JSON.toJson(root)).getAsJsonObject());
    }

    public MapView getMapView(ItemStack s) { return s.getItemMeta() instanceof MapMeta m ? m.getMapView() : null; }
    public int getMapId(ItemStack s) { return s.getItemMeta() instanceof MapMeta m && m.hasMapId() ? m.getMapId() : -1; }
    public boolean isContextual(MapView map) { return map.getRenderers().stream().anyMatch(MapRenderer::isContextual); }
    private MapCanvas render(MapView map, Player player) {
        var canvas = new MapCanvasMock((MapViewMock)map) {};
        canvas.setBase(new byte[128][128]);
        for (var renderer : map.getRenderers()) renderer.render(map,canvas,player);
        return canvas;
    }
    public byte[] getColors(MapView map, Player player) {
        var canvas = render(map,player);
        byte[] pixels = new byte[16384];
        for (int i=0;i<pixels.length;i++) {
            byte color = canvas.getPixel(i%128,i/128);
            if (color != -1) pixels[i] = color;
        }
        return pixels;
    }
    public List<MapCursor> getCursors(MapView map, Player player) {
        var cursors = render(map,player).getCursors();
        List<MapCursor> out = new ArrayList<>();
        for (int i=0;i<cursors.size();i++) out.add(cursors.getCursor(i));
        return out;
    }
    public List<Packets.Icon> toNMSMapIconList(List<MapCursor> cursors) {
        return cursors.stream().filter(MapCursor::isVisible).map(c ->
            new Packets.Icon(c.getRawType(),c.getX(),c.getY(),c.getDirection(),c.caption())).toList();
    }
    public void sendFakeMapUpdate(Player p,int id,List<MapCursor> cursors,byte[] pixels) {
        Packets.send(p,Packets.map(id,0,false,toNMSMapIconList(cursors),0,0,128,128,pixels));
    }
    private byte[] inventorySlot(int index, ItemStack item) {
        Wire w = new Wire(111).v(index);
        Packets.writeItem(w.b,item);
        return w.done();
    }
    public void sendFakePlayerInventory(Player p, Inventory inv, boolean armor, boolean offhand) {
        List<byte[]> slots = new ArrayList<>();
        for (int i=0;i<41;i++) {
            if (i<36 || (i==40 ? offhand : armor)) slots.add(inventorySlot(i,i<inv.getSize()?inv.getItem(i):null));
        }
        Packets.bundle(p,slots);
    }
    public void sendFakeMainHandSlot(Player p, ItemStack s) {
        Packets.send(p,inventorySlot(p.getInventory().getHeldItemSlot(),s));
    }
    public InternalOfflinePlayerInfo loadOfflinePlayer(UUID id, Inventory inv, Inventory ender) {
        Player p = Bukkit.getPlayer(id);
        if (p == null) return new InternalOfflinePlayerInfo(0,true,0,inv,ender);
        for (var pair : List.of(List.of(inv,p.getInventory()),List.of(ender,p.getEnderChest()))) {
            var src = pair.get(1);
            for (int i=0;i<Math.min(src.getSize(),pair.get(0).getSize());i++) pair.get(0).setItem(i,toBukkitCopy(src.getItem(i)));
        }
        return new InternalOfflinePlayerInfo(p.getInventory().getHeldItemSlot(),p.getMainHand()==MainHand.RIGHT,p.getLevel(),inv,ender);
    }
    public int getPing(Player p) { return p.getPing(); }
    public boolean canChatColor(Player p) { return p.getClientOption(com.destroystokyo.paper.ClientOption.CHAT_COLORS_ENABLED); }
    private String skin(com.destroystokyo.paper.profile.PlayerProfile profile) {
        if (profile != null) for (var prop : profile.getProperties()) if ("textures".equals(prop.getName())) return prop.getValue();
        return null;
    }
    public String getSkinValue(Player p) { return skin(p.getPlayerProfile()); }
    public String getSkinValue(ItemMeta m) { return m instanceof SkullMeta skull ? skin(skull.getPlayerProfile()) : null; }
    public void setBossbarTitle(Object bar, Component c) {
        if (bar instanceof net.kyori.adventure.bossbar.BossBar b) b.name(nativeText(c));
        else ((org.bukkit.boss.BossBar)bar).setTitle(InteractiveChatComponentSerializer.legacySection().serialize(c));
    }
    public void sendTitle(Player p, Component title, Component subtitle, Component action, int in, int stay, int out) {
        if (title!=null || subtitle!=null) p.showTitle(Title.title(nativeText(title),nativeText(subtitle),Title.Times.times(
            java.time.Duration.ofMillis(in*50L),java.time.Duration.ofMillis(stay*50L),java.time.Duration.ofMillis(out*50L))));
        if (action!=null) p.sendActionBar(nativeText(action));
    }
    public void sendToast(IICPlayer sender, Player p, String json, ItemStack icon) {
        String id = "interactivechat:mention/"+UUID.randomUUID();
        Wire w = new Wire(134).flag(false).v(1).str(id).flag(false).flag(true)
            .text(TEXT.deserialize(json)).text(net.kyori.adventure.text.Component.empty());
        Packets.writeItem(w.b,icon);
        w.v(0).b.writeInt(2);
        w.v(1).v(1).str("read").flag(false).b.writeFloat(0).writeFloat(0);
        w.v(0).v(1).str(id).v(1).str("read").flag(true).b.writeLong(System.currentTimeMillis());
        Packets.send(p,w.flag(true).done());
        Packets.send(p,new Wire(134).flag(false).v(0).v(1).str(id).v(0).flag(false).done());
    }

    private record Chat(String text,Object unsigned) {}
    public int modernChatSigningGetChatMessageType(Object type) { return type instanceof Number n ? n.intValue() : 0; }
    public Object modernChatSigningGetPlayerChatMessage(String text) { return new Chat(text,null); }
    public Object modernChatSigningGetPlayerChatMessage(String text, Component c) {
        return new Chat(text,c==null ? null : deserializeChatComponent(InteractiveChatComponentSerializer.gson().serialize(c)));
    }
    public Optional<?> modernChatSigningGetUnsignedContent(Object o) { return o instanceof Chat c ? Optional.ofNullable(c.unsigned) : Optional.empty(); }
    public Object modernChatSigningGetSignedContent(Object o) { return o instanceof Chat c ? c.text : o; }
    public boolean modernChatSigningHasWithResult() { return false; }
    public Object modernChatSigningWithResult(Object o,Object value) { return modernChatSigningWithUnsignedContent(o,value); }
    public Object modernChatSigningWithUnsignedContent(Object o,Object value) {
        return new Chat(modernChatSigningGetSignedMessageBodyAContent(o),value);
    }
    public boolean modernChatSigningIsArgumentSignatureClass(Object o) { return o instanceof List<?>; }
    public List<?> modernChatSigningGetArgumentSignatureEntries(Object o) { return o instanceof List<?> list ? list : List.of(); }
    public String modernChatSigningGetSignedMessageBodyAContent(Object o) { return String.valueOf(modernChatSigningGetSignedContent(o)); }
    public boolean modernChatSigningIsChatMessageIllegal(String s) { return s.chars().anyMatch(c -> c<32 || c==127 || c==167); }
    public CompletableFuture<?> modernChatSigningGetChatDecorator(Player p,Component c) {
        return CompletableFuture.completedFuture(deserializeChatComponent(InteractiveChatComponentSerializer.gson().serialize(c)));
    }
    public void chatAsPlayerAsync(Player p,String message,Object decorated) { p.chat(message); }
    public void dispatchCommandAsPlayer(Player p,String command) { p.performCommand(command.startsWith("/") ? command.substring(1) : command); }
    public void modernChatSigningDetectRateSpam(Player p,String message) {
        // Redispatch uses the server's own chat path; counting the same message twice would penalize the sender.
    }
}
