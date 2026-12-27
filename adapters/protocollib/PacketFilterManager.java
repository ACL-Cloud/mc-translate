package com.comphenix.protocol.injector;

import com.comphenix.protocol.NativeManager;
import com.comphenix.protocol.async.AsyncFilterManager;
import com.comphenix.protocol.utility.NativePackages;

public final class PacketFilterManager extends NativeManager {
    public PacketFilterManager(PacketFilterBuilder builder) {
        super(builder.getReporter(),((com.comphenix.protocol.ProtocolLib)builder.getLibrary()).getScheduler());
    }

    public static PacketFilterBuilder newBuilder() {
        NativePackages.initialize();
        return new PacketFilterBuilder() {
            private AsyncFilterManager async;
            public InternalManager build() {
                var manager=new PacketFilterManager(this);
                async=(AsyncFilterManager)manager.getAsynchronousManager();
                return manager;
            }
            public AsyncFilterManager getAsyncManager() { return async; }
        };
    }
}
