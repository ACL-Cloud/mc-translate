package me.neznamy.tab.platforms.bukkit.paper_26_2;

import me.neznamy.tab.platforms.bukkit.provider.ComponentConverter;
import me.neznamy.tab.shared.chat.TabStyle;
import me.neznamy.tab.shared.chat.component.object.*;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.format.*;
import net.kyori.adventure.text.object.*;

/** Texts are built in place by TAB, ours do not change: a text under construction stands for them until it is sent. */
public class NMSComponentConverter extends ComponentConverter<NMSComponentConverter.Draft> {
    public static final class Draft {
        private Component made;
        private Draft(Component c) { made = c; }
        Component text() { return made; }
    }
    static Component text(me.neznamy.tab.shared.chat.component.TabComponent c) { return c == null ? null : ((Draft) c.convert()).made; }

    @Override public Draft newTextComponent(String s) { return new Draft(Component.text(s)); }
    @Override public Draft newTranslatableComponent(String s) { return new Draft(Component.translatable(s)); }
    @Override public Draft newKeybindComponent(String s) { return new Draft(Component.keybind(s)); }
    @Override public Draft newObjectComponent(TabAtlasSprite s) { return new Draft(Component.object(ObjectContents.sprite(Key.key(s.getAtlas()), Key.key(s.getSprite())))); }
    @Override public Draft newObjectComponent(TabPlayerSprite s) {
        var head = ObjectContents.playerHead().hat(s.isShowHat());
        if (s.getId() != null) head.id(s.getId());
        else if (s.getName() != null) head.name(s.getName());
        else if (s.getSkin() != null) head.profileProperty(PlayerHeadObjectContents.property("textures", s.getSkin().getValue(), s.getSkin().getSignature()));
        else throw new IllegalStateException("Player head component does not have id, name or skin set");
        return new Draft(Component.object(head.build()));
    }
    @Override public void applyStyle(Draft d, TabStyle m) {
        Style.Builder s = Style.style();
        if (m.getColor() != null) s.color(TextColor.color(m.getColor().getRgb()));
        if (m.getShadowColor() != null) s.shadowColor(ShadowColor.shadowColor(m.getShadowColor()));
        if (m.getFont() != null) s.font(Key.key(m.getFont()));
        s.decoration(TextDecoration.BOLD, TextDecoration.State.byBoolean(m.getBold())).decoration(TextDecoration.ITALIC, TextDecoration.State.byBoolean(m.getItalic()))
            .decoration(TextDecoration.UNDERLINED, TextDecoration.State.byBoolean(m.getUnderlined())).decoration(TextDecoration.STRIKETHROUGH, TextDecoration.State.byBoolean(m.getStrikethrough()))
            .decoration(TextDecoration.OBFUSCATED, TextDecoration.State.byBoolean(m.getObfuscated()));
        d.made = d.made.style(s.build());
    }
    @Override public void addSibling(Draft d, Draft child) { d.made = d.made.append(child.made); }
}
