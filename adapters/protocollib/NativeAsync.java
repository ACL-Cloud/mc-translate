package com.comphenix.protocol;

import com.comphenix.protocol.async.AsyncFilterManager;
import com.comphenix.protocol.error.ErrorReporter;
import com.comphenix.protocol.events.*;
import com.comphenix.protocol.scheduler.ProtocolScheduler;
import java.util.concurrent.*;

class NativeAsync extends AsyncFilterManager {
    private final ConcurrentMap<Long,CompletableFuture<PacketContainer>> pending=new ConcurrentHashMap<>();
    NativeAsync(ErrorReporter reporter,ProtocolScheduler scheduler) { super(reporter,scheduler); }

    PacketContainer receive(PacketEvent event) {
        // The bridge accepts inbound replacements only while the original request is open.
        var marker=event.getAsyncMarker();
        long key=marker.getOriginalSendingIndex();
        var result=new CompletableFuture<PacketContainer>();
        pending.put(key,result);
        try {
            enqueueSyncPacket(event,marker);
            return result.get(250,TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        } catch (ExecutionException | TimeoutException failure) {
            throw new IllegalStateException(failure);
        } finally { pending.remove(key); }
    }

    void completeInbound(PacketEvent event) {
        var marker=event.getAsyncMarker();
        if (marker.getProcessingDelay()!=1) return;
        var response=pending.get(marker.getOriginalSendingIndex());
        PacketContainer result=event.isCancelled() ? null : event.getPacket();
        // Prevent a second, unsolicited local delivery from the send queue.
        event.setReadOnly(false);
        event.setCancelled(true);
        if (response!=null) response.complete(result);
    }

    @Override public void signalPacketTransmission(PacketEvent event) {
        if (event.isServerPacket()) { super.signalPacketTransmission(event); return; }
        synchronized (event.getAsyncMarker().getProcessingLock()) {
            completeInbound(event);
            super.signalPacketTransmission(event);
        }
    }
}
