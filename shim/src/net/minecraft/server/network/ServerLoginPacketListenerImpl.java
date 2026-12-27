package net.minecraft.server.network;

import com.mojang.authlib.GameProfile;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.PacketListener;

/** Login of a client. The host does the login itself; it only waits here for what a plugin knows about the player. */
public class ServerLoginPacketListenerImpl implements PacketListener {
    public GameProfile authenticatedProfile;
    public boolean iKnowThisMayNotBeTheBestIdeaButPleaseDisableUsernameValidation;
    public String kick;
    private final CountDownLatch known = new CountDownLatch(1);

    public void disconnect(String reason) { kick = reason; known.countDown(); }
    public GameProfile callPlayerPreLoginEvents(GameProfile profile) { return profile; }
    public void startClientVerification(GameProfile profile) { authenticatedProfile = profile; known.countDown(); }

    /** The profile a plugin vouches for; null if none did in this time. */
    public GameProfile answer(int seconds) {
        try { known.await(seconds, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return authenticatedProfile;
    }
}
