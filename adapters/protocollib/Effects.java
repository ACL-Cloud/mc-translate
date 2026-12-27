package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.*;
import com.comphenix.protocol.wrappers.EnumWrappers.*;
import io.netty.buffer.*;
import java.util.*;

class ClientboundRespawnPacket implements Frame {
    public int dimensionType;
    public String dimension="minecraft:overworld";
    public NativeGameMode mode=NativeGameMode.SURVIVAL,previous=NativeGameMode.NOT_SET;
    public boolean flat;
    public String deathDimension;
    public BlockPosition death;
    public int cooldown,seaLevel;
    public byte keep;
    public void transfer(Wire w) {
        dimensionType=w.v(dimensionType); dimension=w.str(dimension);
        mode=NativeGameMode.values()[1+w.v(mode.ordinal()-1)]; previous=NativeGameMode.values()[w.v(previous.ordinal())];
        flat=w.flag(flat);
        if (w.flag(death!=null)) { deathDimension=w.str(deathDimension); death=w.pos(death); }
        cooldown=w.v(cooldown); seaLevel=w.v(seaLevel); keep=w.octet(keep);
    }
}
class ClientboundBlockEntityDataPacket implements Frame {
    public BlockPosition position=BlockPosition.ORIGIN;
    public int type;
    public com.comphenix.protocol.wrappers.nbt.NbtBase<?> nbt;
    public void transfer(Wire w) { position=w.pos(position); type=w.v(type); nbt=Tags.transfer(w,nbt); }
}
class ClientboundSoundPacket implements Frame {
    public SoundRef sound=SoundRef.direct(new MinecraftKey("ambient.cave"));
    public SoundCategory category=SoundCategory.MASTER;
    public int x,y,z;
    public float volume,pitch;
    public long seed;
    public void transfer(Wire w) {
        int id=w.v(sound.id());
        if (id==0) {
            String name=w.str(sound.key().getFullKey());
            Float range=w.flag(sound.range()!=null) ? w.f(w.read?0:sound.range()) : null;
            if (w.read) sound=new SoundRef(0,Wire.key(name),range);
        } else if (w.read) sound=new SoundRef(id,null,null);
        category=SoundCategory.values()[w.v(category.ordinal())];
        x=w.i(x); y=w.i(y); z=w.i(z); volume=w.f(volume); pitch=w.f(pitch); seed=w.l(seed);
    }
}
class ClientboundLevelParticlesPacket implements Frame {
    public WrappedParticle<?> particle=ParticleData.of(0,new byte[0]);
    public boolean force,important;
    public double x,y,z;
    public float offsetX,offsetY,offsetZ,speedX,speedY,speedZ;
    public int count,randomization;
    public void transfer(Wire w) {
        particle=particle(w,particle);
        force=w.flag(force); important=w.flag(important);
        x=w.d(x); y=w.d(y); z=w.d(z); offsetX=w.f(offsetX); offsetY=w.f(offsetY); offsetZ=w.f(offsetZ);
        speedX=w.f(speedX); speedY=w.f(speedY); speedZ=w.f(speedZ); count=w.v(count); randomization=w.v(randomization);
    }
    static WrappedParticle<?> particle(Wire w,WrappedParticle<?> particle) {
        int id=w.v(w.read ? 0 : ParticleData.id(particle));
        if (w.read) {
            int start=w.b.readerIndex();
            switch (id) {
                case 1,2,37,115,121,125 -> w.v(0);
                case 7,10,15,28,47,49,53,83,84 -> w.b.skipBytes(4);
                case 8,9,21,23,57 -> w.b.skipBytes(8);
                case 22 -> w.b.skipBytes(12);
                case 58 -> {
                    int type=w.v(0),amount=w.v(0),components=w.b.readerIndex();
                    if (w.v(0)==0) {
                        for (int n=w.count(0);n>0;n--) w.v(0);
                    } else {
                        ByteBuf plain=Unpooled.buffer();
                        try {
                            Wire out=new Wire(plain,false); out.v(amount); out.v(type);
                            int header=plain.writerIndex();
                            plain.writeBytes(w.b,components,w.b.writerIndex()-components);
                            nativehost.Items.read(plain);
                            w.b.readerIndex(components+plain.readerIndex()-header);
                        } finally { plain.release(); }
                    }
                }
                case 59 -> {
                    if (w.v(0)==0) w.b.skipBytes(8); else { w.v(0); w.b.skipBytes(4); }
                    w.v(0);
                }
                case 60 -> { w.b.skipBytes(28); w.v(0); }
            }
            particle=ParticleData.of(id,ByteBufUtil.getBytes(w.b,start,w.b.readerIndex()-start));
        } else w.b.writeBytes(ParticleData.bytes(particle));
        return particle;
    }
}
