package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.reflect.EquivalentConverter;
import com.comphenix.protocol.reflect.accessors.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import org.bukkit.util.Vector;

public class WrappedEnumEntityUseAction extends AbstractWrapper implements ClonableWrapper {
    public static final EquivalentConverter<WrappedEnumEntityUseAction> CONVERTER=Converters.handle(
        WrappedEnumEntityUseAction::getHandle,WrappedEnumEntityUseAction::fromHandle,WrappedEnumEntityUseAction.class);
    private static class Action {
        EntityUseAction type;
        Hand hand;
        Vector hit;
        Action(EntityUseAction type,Hand hand,Vector hit) { this.type=type; this.hand=hand; this.hit=hit; }
    }
    private WrappedEnumEntityUseAction(Object o) { super(Action.class); setHandle(o); }
    public static WrappedEnumEntityUseAction fromHandle(Object o) { return new WrappedEnumEntityUseAction(o); }
    public static WrappedEnumEntityUseAction attack() { return fromHandle(new Action(EntityUseAction.ATTACK,null,null)); }
    public static WrappedEnumEntityUseAction interact(Hand hand) { return fromHandle(new Action(EntityUseAction.INTERACT,hand,null)); }
    public static WrappedEnumEntityUseAction interactAt(Hand hand,Vector hit) { return fromHandle(new Action(EntityUseAction.INTERACT_AT,hand,hit)); }
    public EntityUseAction getAction() { return ((Action)handle).type; }
    public Hand getHand() { return ((Action)handle).hand; }
    public void setHand(Hand hand) { ((Action)handle).hand=hand; }
    public Vector getPosition() { return ((Action)handle).hit; }
    public void setPosition(Vector v) { ((Action)handle).hit=v; }
    public WrappedEnumEntityUseAction deepClone() {
        return fromHandle(new Action(getAction(),getHand(),getPosition()==null ? null : getPosition().clone()));
    }
    public FieldAccessor getPositionAccessor() { return Accessors.getFieldAccessor(Action.class,Vector.class,true); }
}
