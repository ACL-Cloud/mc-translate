package io.lumine.mythic.core.volatilecode.v26_3;

import io.lumine.mythic.api.volatilecode.handlers.*;
import java.util.*;
import nativehost.*;
import org.bukkit.*;
import org.bukkit.entity.*;

public final class Effects implements VolatileParticleHandler,VolatilePacketHandler {
    public void sendParticle(Collection<? extends Player> players,Particle type,Object data,double x,double y,double z,
            int count,float dx,float dy,float dz,float speed,boolean force) {
        if (players.isEmpty() || type==null) return;
        byte[] raw=MythicWire.particle(type,data,x,y,z,count,dx,dy,dz,speed,force);
        if (raw!=null) for (Player p : players) if (VolatileParticleHandler.shouldDispatchTo(p)) Packets.send(p,raw);
    }
    public ParticleBundle openBundle(Collection<? extends Player> players,int size) {
        if (size==1) return ParticleBundle.direct(this,players);
        return new ParticleBundle() {
            private final List<byte[]> batch=new ArrayList<>(Math.clamp(size,0,512));
            public void add(Particle type,Object data,double x,double y,double z,int count,float dx,float dy,float dz,float speed,boolean force) {
                if (players.isEmpty() || type==null) return;
                byte[] raw=MythicWire.particle(type,data,x,y,z,count,dx,dy,dz,speed,force);
                if (raw!=null) batch.add(raw);
                if (batch.size()==512) flush();
            }
            private void flush() {
                if (batch.isEmpty()) return;
                var packets=List.copyOf(batch);
                batch.clear();
                for (Player p : players) if (VolatileParticleHandler.shouldDispatchTo(p)) Packets.bundle(p,packets);
            }
            public void close() { flush(); }
        };
    }
    private volatile boolean actions;
    public void enablePlayerActionEvent() { actions=true; }
    public void injectPlayer(Player p) { MythicChannel.attach(p,() -> actions); }
    public void ejectPlayer(Player p) { MythicChannel.attach(p,null); }
    public void setPlayerPositionSilent(Player p,double x,double y,double z) {
        var pos=p.getLocation();
        pos.set(x,y,z);
        p.teleport(pos);
    }
    public int spawnFakeCamera(Player p,double x,double y,double z,float yaw,float pitch,int duration) {
        int id=Packets.nextId();
        var pos=new Location(p.getWorld(),x,y,z,yaw,pitch);
        Packets.bundle(p,List.of(Packets.add(id,UUID.randomUUID(),EntityType.ITEM_DISPLAY,pos,yaw,0,null),
            new Packets.Meta(id).bool(5,true).integer(10,Math.clamp(duration,0,59)).build(),Packets.camera(id)));
        return id;
    }
    public void moveFakeCamera(Player p,int id,double x,double y,double z,float yaw,float pitch) {
        Packets.send(p,Packets.sync(id,new Location(p.getWorld(),x,y,z,yaw,pitch),yaw,false));
    }
    public void removeFakeCamera(Player p,int id) { Packets.bundle(p,List.of(Packets.camera(p.getEntityId()),Packets.remove(id))); }
}
