package com.mojang.authlib;

public interface ProfileLookupCallback {
    void onProfileLookupSucceeded(String name, java.util.UUID id);
    void onProfileLookupFailed(String name, Exception error);
}
