package xyz.jpenilla.squaremap.paper.player;

import net.kyori.adventure.text.Component;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import squaremap.libraries.com.google.inject.*;
import xyz.jpenilla.squaremap.common.player.AbstractPlayerManager;
import xyz.jpenilla.squaremap.common.server.ServerAccess;

@Singleton
public final class PaperPlayerManager extends AbstractPlayerManager {
    public final NamespacedKey hiddenKey;
    @Inject public PaperPlayerManager(ServerAccess access,JavaPlugin plugin) {
        super(access);
        hiddenKey=new NamespacedKey(plugin,"hidden");
    }
    private static Player player(ServerPlayer handle) { return handle.getBukkitEntity(); }
    protected boolean persistentHidden(ServerPlayer handle) {
        var flag=player(handle).getPersistentDataContainer().get(hiddenKey,PersistentDataType.BYTE);
        return flag!=null && flag!=0;
    }
    protected void persistentHidden(ServerPlayer handle,boolean hidden) {
        var data=player(handle).getPersistentDataContainer();
        if (hidden) data.set(hiddenKey,PersistentDataType.BYTE,(byte)1);
        else data.remove(hiddenKey);
    }
    public boolean otherwiseHidden(ServerPlayer handle) { return player(handle).hasMetadata("NPC"); }
    public Component displayName(ServerPlayer handle) { return player(handle).displayName(); }
}
