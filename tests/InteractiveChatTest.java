import com.comphenix.protocol.injector.netty.WirePacket;
import com.comphenix.protocol.PacketType.Play.Server;
import com.comphenix.protocol.events.PacketContainer;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.event.ClickEvent;
import com.loohp.interactivechat.utils.ChatComponentType;
import com.loohp.interactivechat.InteractiveChat;
import com.loohp.interactivechat.libs.com.loohp.platformscheduler.Scheduler;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.nms.NMS;
import com.loohp.interactivechat.objectholders.CustomTabCompletionAction;
import com.loohp.interactivechat.utils.MCVersion;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.*;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.mockbukkit.mockbukkit.MockBukkit;

public final class InteractiveChatTest {
    public static void main(String[] args) throws Exception {
        MockBukkit.mock();
        try {
            InteractiveChat.version=MCVersion.V26_4_1;
            var nms=NMS.getInstance();
            if (!Scheduler.isPrimaryThread()) throw new AssertionError("Bukkit scheduler");
            var item=new ItemStack(Material.DIAMOND_SWORD);
            item.editMeta(m->m.lore(List.of(net.kyori.adventure.text.Component.text("Épée"))));
            nms.setItemStackDisplayName(item,Component.text("Test"));
            if (nms.getItemStackLore(item).size()!=1 || nms.getItemStackDisplayName(item)==null) throw new AssertionError("name/lore");
            if (nms.getRarityColor(item)==null || nms.isWearable(item) || !nms.isWearable(new ItemStack(Material.DIAMOND_HELMET)))
                throw new AssertionError("rarity/equipment");
            for (var material:List.of(Material.STONE,Material.AIR,Material.PLAYER_HEAD,Material.POTION)) {
                var stack=new ItemStack(material);
                if (nms.getItemStackDefaultName(stack)==null || nms.getRarityColor(stack)==null) throw new AssertionError(material);
            }
            var snbt=nms.getNMSItemStackJson(item);
            if (!item.equals(nms.getItemFromNBTJson(snbt))) throw new AssertionError(snbt);
            if (nms.fromSNBT(snbt).getTag()==null) throw new AssertionError("SNBT");
            var data=nms.getNMSItemStackDataComponents(item);
            if (!item.equals(nms.getItemStackFromDataComponents(new ItemStack(item.getType()),data))) throw new AssertionError(data);
            var type=ChatComponentType.IChatBaseComponent;
            var click=ClickEvent.runCommand("/interactivechat viewinv abc");
            var text=Component.text("[inv]").clickEvent(click);
            for (var packet:List.of(Server.SYSTEM_CHAT,Server.CHAT)) {
                var message=new PacketContainer(packet);
                int index=packet==Server.SYSTEM_CHAT ? 0 : 5;
                if (packet==Server.CHAT) message.getChatComponents().write(1,com.comphenix.protocol.wrappers.WrappedChatComponent.fromText("sender"));
                message.getModifier().write(index,type.convertTo(text,false));
                var copy=message.deepClone().getModifier().read(index);
                if (!click.equals(type.convertFrom(copy,null).clickEvent())) throw new AssertionError("click event");
            }
            var custom=nms.createCustomTabCompletionPacket(CustomTabCompletionAction.ADD,List.of("@x"));
            if (!Arrays.equals(WirePacket.bytesFromPacket(custom),new byte[]{0,1,2,64,120})) throw new AssertionError("custom completion");
            var range=StringRange.between(1,3);
            var tip=(Message)nms.deserializeChatComponent("{\"text\":\"info\",\"color\":\"gold\"}");
            var tab=nms.createCommandSuggestionPacket(42,new Suggestions(range,List.of(new Suggestion(range,"abc",tip))));
            var reply=nms.readCommandSuggestionPacket(tab.deepClone());
            var suggestion=((Suggestions)reply.getSuggestion()).getList().getFirst();
            if (reply.getPosition()!=42 || !range.equals(suggestion.getRange()) || !nms.serializeChatComponent(suggestion.getTooltip(),null).contains("gold"))
                throw new AssertionError("Brigadier");
            System.out.println("InteractiveChat item, scheduler, chat clicks and ProtocolLib completions OK");
        } finally { MockBukkit.unmock(); }
    }
}
