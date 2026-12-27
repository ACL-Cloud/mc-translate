package net.minecraft.network.protocol.game;

import net.minecraft.network.chat.Component;
import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import java.util.*;

class ClientboundSetPlayerTeamPacket implements Frame {
    public String name="";
    public int method;
    public Optional<WrappedTeamParameters> parameters=Optional.empty();
    public Collection<String> members=new ArrayList<>();
    public void transfer(Wire w) {
        name=w.str(name); method=w.u(method);
        if (method==0 || method==2) {
            var p=parameters.orElseGet(()->WrappedTeamParameters.newBuilder().build());
            var display=w.text(p.getDisplayName()); var prefix=w.text(p.getPrefix()); var suffix=w.text(p.getSuffix());
            var visibility=TeamVisibility.values()[w.v(p.getNametagVisibility().ordinal())];
            var collision=TeamCollisionRule.values()[w.v(p.getCollisionRule().ordinal())];
            int color=p.getColor().ordinal();
            var formatting=w.flag(color<16) ? ChatFormatting.values()[w.v(color)] : ChatFormatting.RESET;
            int options=w.u(p.getOptions());
            if (w.read) parameters=Optional.of(WrappedTeamParameters.newBuilder().displayName(display).prefix(prefix).suffix(suffix)
                .nametagVisibility(visibility).collisionRule(collision).color(formatting).options(options).build());
        }
        if (method==0 || method==3 || method==4) {
            int n=w.count(members.size());
            if (w.read) for (int i=0;i<n;i++) members.add(w.str(null)); else members.forEach(w::str);
        }
    }
}
class ClientboundSetDisplayObjectivePacket implements Frame {
    public DisplaySlot slot=DisplaySlot.LIST;
    public String objective="";
    public void transfer(Wire w) { slot=DisplaySlot.values()[w.v(slot.ordinal())]; objective=w.str(objective); }
}
class ClientboundSetObjectivePacket implements Frame {
    public String name="";
    public Component display;
    public RenderType render=RenderType.INTEGER;
    public int method;
    public WrappedNumberFormat numberFormat;
    static WrappedNumberFormat format(Wire w,WrappedNumberFormat data) {
        if (!w.flag(data!=null)) return null;
        int kind=w.v(data instanceof WrappedNumberFormat.Fixed ? 2 : data instanceof WrappedNumberFormat.Styled ? 1 : 0);
        return switch(kind) {
            case 0 -> WrappedNumberFormat.blank();
            case 1 -> WrappedNumberFormat.styled(w.style(w.read ? null : ((WrappedNumberFormat.Styled)data).getStyle()));
            case 2 -> WrappedNumberFormat.fixed(w.text(w.read ? null : ((WrappedNumberFormat.Fixed)data).getContent()));
            default -> throw new IllegalArgumentException("Invalid score format");
        };
    }
    public void transfer(Wire w) {
        name=w.str(name); method=w.u(method);
        if (method!=1) { display=w.component(display); render=RenderType.values()[w.v(render.ordinal())]; numberFormat=format(w,numberFormat); }
    }
}
class ClientboundSetScorePacket implements Frame {
    public String owner="",objective="";
    public int score;
    public Component display;
    public WrappedNumberFormat numberFormat;
    public void transfer(Wire w) {
        owner=w.str(owner); objective=w.str(objective); score=w.v(score);
        display=w.optionalComponent(display); numberFormat=ClientboundSetObjectivePacket.format(w,numberFormat);
    }
}
class ClientboundResetScorePacket implements Frame {
    public String owner="",objective;
    public void transfer(Wire w) { owner=w.str(owner); objective=w.flag(objective!=null) ? w.str(objective) : null; }
}
class ClientboundBossEventPacket implements Frame {
    public UUID id=new UUID(0,0);
    public int action;
    public Component title;
    public float health;
    public int color,division;
    public byte flags;
    public void transfer(Wire w) {
        id=w.uuid(id); action=w.v(action);
        if (action==0 || action==3) title=w.component(title);
        if (action==0 || action==2) health=w.f(health);
        if (action==0 || action==4) { color=w.v(color); division=w.v(division); }
        if (action==0 || action==5) flags=w.octet(flags);
    }
}
