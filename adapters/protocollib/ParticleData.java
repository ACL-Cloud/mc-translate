package com.comphenix.protocol.wrappers;

public final class ParticleData {
    private ParticleData() {}
    public static WrappedParticle<?> of(int id,byte[] bytes) { return WrappedParticle.wire(id,bytes); }
    public static int id(WrappedParticle<?> particle) { return particle.wireId(); }
    public static byte[] bytes(WrappedParticle<?> particle) { return particle.wireData(); }
}
