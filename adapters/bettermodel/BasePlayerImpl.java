package kr.toxicity.model.bukkit.nms.v26_R4;

import com.google.gson.JsonParser;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import kr.toxicity.model.api.armor.*;
import kr.toxicity.model.api.bukkit.entity.BaseBukkitPlayer;
import kr.toxicity.model.api.platform.PlatformPlayer;
import kr.toxicity.model.api.player.PlayerSkinParts;
import kr.toxicity.model.api.profile.*;
import org.bukkit.Registry;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.*;

public final class BasePlayerImpl extends BaseEntityImpl implements BaseBukkitPlayer,PlayerArmor {
    BasePlayerImpl(PlatformPlayer player) { super(player); }
    public java.util.stream.Stream<PlatformPlayer> trackedBy() { return java.util.stream.Stream.concat(java.util.stream.Stream.of(platform()),super.trackedBy()); }
    public PlatformPlayer platform() { return (PlatformPlayer)super.platform(); }
    public void updateInventory() { entity().updateInventory(); }
    public PlayerArmor armors() { return this; }
    public PlayerSkinParts skinParts() { return PlayerSkinParts.DEFAULT; }
    public ArmorItem helmet() { return armor(entity().getInventory().getHelmet()); }
    public ArmorItem chestplate() { return armor(entity().getInventory().getChestplate()); }
    public ArmorItem leggings() { return armor(entity().getInventory().getLeggings()); }
    public ArmorItem boots() { return armor(entity().getInventory().getBoots()); }
    private ArmorItem armor(ItemStack stack) {
        if (stack==null || stack.isEmpty()) return ArmorItem.EMPTY;
        var meta = stack.getItemMeta();
        String type = stack.getType().getKey().getKey().replaceFirst("_(helmet|chestplate|leggings|boots)$","");
        var trim = meta instanceof ArmorMeta armor && armor.hasTrim() ? armor.getTrim() : null;
        return new ArmorItem(meta instanceof LeatherArmorMeta l ? l.getColor().asRGB() : null,type,
            trim==null ? null : Registry.TRIM_PATTERN.getKeyOrThrow(trim.getPattern()).getKey(),
            trim==null ? null : Registry.TRIM_MATERIAL.getKeyOrThrow(trim.getMaterial()).getKey());
    }
    public ModelProfile profile() {
        var info = new ModelProfileInfo(uuid(),entity().getName());
        for (var prop : entity().getPlayerProfile().getProperties()) if (prop.getName().equals("textures")) {
            try {
                String raw = prop.getValue();
                var textures = JsonParser.parseString(new String(Base64.getDecoder().decode(raw),StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("textures");
                var skin = textures.getAsJsonObject("SKIN");
                var cape = textures.getAsJsonObject("CAPE");
                var metadata = skin==null ? null : skin.getAsJsonObject("metadata");
                return ModelProfile.of(info,new ModelProfileSkin(skin==null ? null : URI.create(skin.get("url").getAsString()),
                    cape==null ? null : URI.create(cape.get("url").getAsString()),
                    metadata!=null && metadata.has("model") && "slim".equals(metadata.get("model").getAsString()),raw));
            } catch (RuntimeException invalid) { return ModelProfile.of(info); }
        }
        return ModelProfile.of(info);
    }
}
