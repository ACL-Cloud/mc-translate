package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import org.bukkit.util.Vector;

class ServerboundInteractPacket implements Frame {
    public int id;
    public WrappedEnumEntityUseAction action=WrappedEnumEntityUseAction.interactAt(Hand.MAIN_HAND,new Vector());
    public boolean sneaking;
    public void transfer(Wire w) {
        id=w.v(id);
        if (w.read && !w.b.isReadable()) { action=WrappedEnumEntityUseAction.attack(); return; }
        if (action.getAction()==EntityUseAction.ATTACK) return;
        Hand hand=Hand.values()[w.v(action.getHand().ordinal())];
        Vector hit=ClientboundSetEntityMotionPacket.motion(w,action.getPosition());
        if (w.read) action=WrappedEnumEntityUseAction.interactAt(hand,hit);
        sneaking=w.flag(sneaking);
    }
}
class ServerboundUseItemPacket implements Frame {
    public Hand hand=Hand.MAIN_HAND;
    public int sequence;
    public float yaw,pitch;
    public void transfer(Wire w) { hand=Hand.values()[w.v(hand.ordinal())]; sequence=w.v(sequence); yaw=w.f(yaw); pitch=w.f(pitch); }
}
class ServerboundUseItemOnPacket implements Frame {
    public Hand hand=Hand.MAIN_HAND;
    public MovingObjectPositionBlock hit=new MovingObjectPositionBlock(BlockPosition.ORIGIN,new Vector(),Direction.DOWN,false);
    public boolean border;
    public int sequence;
    public void transfer(Wire w) {
        hand=Hand.values()[w.v(hand.ordinal())];
        BlockPosition p=w.pos(hit.getBlockPosition());
        Direction face=Direction.values()[w.v(hit.getDirection().ordinal())];
        Vector relative=hit.getPosVector().clone().subtract(p.toVector());
        float x=w.f((float)relative.getX());
        float y=w.f((float)relative.getY()),z=w.f((float)relative.getZ());
        boolean inside=w.flag(hit.isInsideBlock());
        if (w.read) hit=new MovingObjectPositionBlock(p,p.toVector().add(new Vector(x,y,z)),face,inside);
        border=w.flag(border); sequence=w.v(sequence);
    }
}
class ServerboundPlayerActionPacket implements Frame {
    public BlockPosition position=BlockPosition.ORIGIN;
    public Direction direction=Direction.DOWN;
    private static final PlayerDigType[] DIG={PlayerDigType.START_DESTROY_BLOCK,null,PlayerDigType.ABORT_DESTROY_BLOCK,
        PlayerDigType.STOP_DESTROY_BLOCK,PlayerDigType.DROP_ALL_ITEMS,PlayerDigType.DROP_ITEM,PlayerDigType.RELEASE_USE_ITEM,
        null,PlayerDigType.SWAP_HELD_ITEMS,null};
    public PlayerDigType action=PlayerDigType.START_DESTROY_BLOCK;
    public Integer extendedAction;
    public int sequence;
    public void transfer(Wire w) {
        if (w.read) {
            int code=w.v(0);
            action=DIG[code];
            if (action==null) extendedAction=code;
        } else w.v(action==null ? extendedAction : java.util.Arrays.asList(DIG).indexOf(action));
        position=w.pos(position);
        direction=Direction.values()[w.u(direction.ordinal())]; sequence=w.v(sequence);
    }
}
class ServerboundSwingPacket implements Frame {
    public void transfer(Wire w) {}
}
class ServerboundPlayerCommandPacket implements Frame {
    public int id;
    public PlayerAction action=PlayerAction.STOP_SLEEPING;
    public int jump;
    public void transfer(Wire w) {
        id=w.v(id); action=PlayerAction.values()[w.v(action.ordinal()-2)+2]; jump=w.v(jump);
    }
}
class ServerboundMovePlayerPacket {
    static abstract class Move implements Frame {
        public boolean ground,collision;
        void flags(Wire w) {
            int flags=w.u((ground?1:0)|(collision?2:0)); ground=(flags&1)!=0; collision=(flags&2)!=0;
        }
    }
    static class Pos extends Move {
        public double x,y,z;
        void position(Wire w) { x=w.d(x); y=w.d(y); z=w.d(z); }
        public void transfer(Wire w) { position(w); flags(w); }
    }
    static class PosRot extends Pos {
        public float yaw,pitch;
        public void transfer(Wire w) { position(w); yaw=w.f(yaw); pitch=w.f(pitch); flags(w); }
    }
    static class Rot extends Move {
        public float yaw,pitch;
        public void transfer(Wire w) { yaw=w.f(yaw); pitch=w.f(pitch); flags(w); }
    }
}
class ServerboundClientInformationPacket implements Frame {
    public String locale="en_us";
    public int distance;
    public ChatVisibility visibility=ChatVisibility.FULL;
    public boolean colors;
    public int skin,mainHand;
    public boolean filtering,listing;
    public Integer particles;
    public void transfer(Wire w) {
        locale=w.str(locale); distance=w.octet((byte)distance); visibility=ChatVisibility.values()[w.v(visibility.ordinal())];
        colors=w.flag(colors); skin=w.u(skin); mainHand=w.v(mainHand); filtering=w.flag(filtering); listing=w.flag(listing);
        if (w.read ? w.b.isReadable() : particles!=null) particles=w.v(w.read ? 0 : particles);
    }
}
class ServerboundCommandSuggestionPacket implements Frame {
    public int id;
    public String command="";
    public void transfer(Wire w) { id=w.v(id); command=w.str(command); }
}
class ServerboundClientCommandPacket implements Frame {
    public ClientCommand command=ClientCommand.PERFORM_RESPAWN;
    public void transfer(Wire w) { command=ClientCommand.values()[w.v(command.ordinal())]; }
}
