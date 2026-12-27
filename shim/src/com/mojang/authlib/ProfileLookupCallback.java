package com.mojang.authlib;

import java.util.UUID;

/** What a plugin gives to hear the result of a search for a player by name. */
public interface ProfileLookupCallback {
    void onProfileLookupSucceeded(String name, UUID id);

    void onProfileLookupFailed(String name, Exception reason);
}
