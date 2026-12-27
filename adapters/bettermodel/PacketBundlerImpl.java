package kr.toxicity.model.bukkit.nms.v26_R4;

import java.util.*;
import kr.toxicity.model.api.bukkit.platform.BukkitPlayer;
import kr.toxicity.model.api.nms.PacketBundler;
import kr.toxicity.model.api.platform.PlatformPlayer;
import nativehost.Packets;

public final class PacketBundlerImpl implements PacketBundler {
    private final List<byte[]> packets;
    public PacketBundlerImpl(int size) { packets = new ArrayList<>(Math.max(0,size)); }
    static void add(PacketBundler bundle,byte[] packet) { ((PacketBundlerImpl)bundle).packets.add(packet); }
    public int size() { return packets.size(); }
    public boolean isEmpty() { return packets.isEmpty(); }
    public void send(PlatformPlayer player,Runnable after) {
        var p = ((BukkitPlayer)player).source();
        if (!p.isOnline() || packets.isEmpty()) { after.run(); return; }
        for (int i=0;i<packets.size();i+=4096)
            Packets.bundle(p,List.copyOf(packets.subList(i,Math.min(i+4096,packets.size()))));
        Packets.channel(p).eventLoop().execute(after);
    }
}
