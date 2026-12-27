package net.minecraft.network.protocol.game;

class ClientboundPlayerAbilitiesPacket implements Frame {
    public boolean invulnerable,flying,allowFlight,creative;
    public float speed,fov;
    public void transfer(Wire w) {
        int bits=w.u((invulnerable?1:0)|(flying?2:0)|(allowFlight?4:0)|(creative?8:0));
        invulnerable=(bits&1)!=0; flying=(bits&2)!=0; allowFlight=(bits&4)!=0; creative=(bits&8)!=0;
        speed=w.f(speed); fov=w.f(fov);
    }
}
class ClientboundGameEventPacket implements Frame {
    public int event;
    public float value;
    public void transfer(Wire w) { event=w.u(event); value=w.f(value); }
}
class ClientboundSetExperiencePacket implements Frame {
    public float progress;
    public int total,level;
    public void transfer(Wire w) { progress=w.f(progress); level=w.v(level); total=w.v(total); }
}
class ClientboundSetHealthPacket implements Frame {
    public float health;
    public int food;
    public float saturation;
    public void transfer(Wire w) { health=w.f(health); food=w.v(food); saturation=w.f(saturation); }
}
