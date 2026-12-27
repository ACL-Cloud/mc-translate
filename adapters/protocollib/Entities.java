package net.minecraft.network.protocol.game;

import java.util.*;
import nativehost.Packets;
import org.bukkit.entity.EntityType;
import org.bukkit.util.Vector;

class ClientboundSetEntityMotionPacket implements Frame {
    public int id;
    public Vector motion=new Vector();
    static Vector motion(Wire w,Vector v) {
        if (!w.read) { Packets.writeMotion(w.b,v); return v; }
        long bits=w.b.readUnsignedByte();
        if (bits==0) return new Vector();
        bits|=(long)w.b.readUnsignedByte()<<8 | w.b.readUnsignedInt()<<16;
        long scale=bits&3;
        if ((bits&4)!=0) scale|=Integer.toUnsignedLong(w.v(0))<<2;
        double[] a=new double[3];
        for (int i=0;i<3;i++) a[i]=(((bits>>>(3+15*i))&32767)/16383d-1)*scale;
        return new Vector(a[0],a[1],a[2]);
    }
    public void transfer(Wire w) { id=w.v(id); motion=motion(w,motion); }
}
class ClientboundAddEntityPacket implements Frame {
    public int id;
    public UUID uuid=new UUID(0,0);
    public EntityType type;
    public double x,y,z;
    public Vector motion=new Vector();
    public byte pitch,yaw,head;
    public int data;
    private static final Map<Integer,EntityType> TYPES=new HashMap<>();
    static {
        for (EntityType type:EntityType.values()) if (type!=EntityType.UNKNOWN) {
            try { TYPES.put(Packets.type(type),type); }
            catch (IllegalArgumentException ignored) {}
        }
    }
    public void transfer(Wire w) {
        id=w.v(id); uuid=w.uuid(uuid);
        if (w.read) type=Objects.requireNonNull(TYPES.get(w.v(0))); else w.v(type==null ? 0 : Packets.type(type));
        x=w.d(x); y=w.d(y); z=w.d(z); motion=ClientboundSetEntityMotionPacket.motion(w,motion);
        pitch=w.octet(pitch); yaw=w.octet(yaw); head=w.octet(head); data=w.v(data);
    }
}
class ClientboundRemoveEntitiesPacket implements Frame {
    public List<Integer> ids=new ArrayList<>();
    static void ids(Wire w,List<Integer> ids) {
        int n=w.count(ids.size());
        for (int i=0;i<n;i++) if (w.read) ids.add(w.v(0)); else w.v(ids.get(i));
    }
    public void transfer(Wire w) { ids(w,ids); }
}
class ClientboundSetPassengersPacket implements Frame {
    public int vehicle;
    public int[] passengers=new int[0];
    public void transfer(Wire w) {
        vehicle=w.v(vehicle); int n=w.count(passengers.length);
        if (w.read) passengers=new int[n];
        for (int i=0;i<n;i++) passengers[i]=w.v(passengers[i]);
    }
}
class ClientboundMoveEntityPacket {
    static class Pos implements Frame {
        public int id;
        public short dx,dy,dz;
        public boolean ground;
        public void transfer(Wire w) {
            id=w.v(id); ground=w.flag(ground); dx=w.s(dx); dy=w.s(dy); dz=w.s(dz);
        }
    }
    static class PosRot extends Pos {
        public byte yaw,pitch;
        public void transfer(Wire w) { super.transfer(w); yaw=w.octet(yaw); pitch=w.octet(pitch); }
    }
    static class Rot implements Frame {
        public int id;
        public byte yaw,pitch;
        public boolean ground;
        public void transfer(Wire w) { id=w.v(id); ground=w.flag(ground); yaw=w.octet(yaw); pitch=w.octet(pitch); }
    }
}
class ClientboundPlayerPositionPacket implements Frame {
    public int id;
    public double x,y,z,dx,dy,dz;
    public float yaw,pitch;
    public int flags;
    public void transfer(Wire w) {
        id=w.v(id); x=w.d(x); y=w.d(y); z=w.d(z); dx=w.d(dx); dy=w.d(dy); dz=w.d(dz);
        yaw=w.f(yaw); pitch=w.f(pitch); flags=w.i(flags);
    }
}
class ClientboundTeleportEntityPacket extends ClientboundPlayerPositionPacket {
    public boolean ground;
    public void transfer(Wire w) { super.transfer(w); ground=w.flag(ground); }
}
class ClientboundEntityPositionSyncPacket implements Frame {
    public int id,sequence;
    public double x,y,z;
    public float yaw,pitch,head;
    public boolean ground;
    public void transfer(Wire w) {
        id=w.v(id); sequence=w.v(sequence); x=w.d(x); y=w.d(y); z=w.d(z);
        yaw=w.f(yaw); pitch=w.f(pitch); head=w.f(head); ground=w.flag(ground);
    }
}
class ClientboundRotateHeadPacket implements Frame {
    public int id;
    public byte yaw;
    public void transfer(Wire w) { id=w.v(id); yaw=w.octet(yaw); }
}
class ClientboundAnimatePacket implements Frame {
    public int id,action;
    public void transfer(Wire w) { id=w.v(id); action=w.u(action); }
}
class ClientboundEntityEventPacket implements Frame {
    public int id;
    public byte event;
    public void transfer(Wire w) { id=w.i(id); event=w.octet(event); }
}
