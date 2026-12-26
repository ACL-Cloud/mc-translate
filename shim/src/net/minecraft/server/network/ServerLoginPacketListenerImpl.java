package net.minecraft.server.network;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.PacketListener;

/** Login of a client. The host does the login itself, so nothing is waiting here. */
public class ServerLoginPacketListenerImpl implements PacketListener {
    public GameProfile authenticatedProfile;
    public boolean iKnowThisMayNotBeTheBestIdeaButPleaseDisableUsernameValidation;
    public void disconnect(String reason) {}
    public GameProfile callPlayerPreLoginEvents(GameProfile profile) { return profile; }
    public void startClientVerification(GameProfile profile) { authenticatedProfile = profile; }
}
