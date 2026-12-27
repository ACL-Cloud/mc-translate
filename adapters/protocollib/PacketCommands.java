package com.comphenix.protocol;

import com.comphenix.protocol.events.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.network.protocol.game.Frame;
import org.bukkit.command.*;

final class PacketCommands implements CommandExecutor {
    private final ProtocolLib plugin;
    private final NativeManager manager;
    private final Set<PacketType> watched=ConcurrentHashMap.newKeySet();
    private final Set<PacketType> detailed=ConcurrentHashMap.newKeySet();
    private final Map<String,Filter> filters=new ConcurrentHashMap<>();
    private PacketListener monitor;
    private record Filter(Set<PacketType> types,String player) {
        boolean matches(PacketEvent event) {
            return types.contains(event.getPacketType()) &&
                (player==null || event.getPlayer()!=null && player.equalsIgnoreCase(event.getPlayer().getName()));
        }
    }
    PacketCommands(ProtocolLib plugin,NativeManager manager) { this.plugin=plugin; this.manager=manager; }
    static Set<PacketType> select(String side,String range) {
        boolean server=switch (side.toLowerCase(Locale.ROOT)) {
            case "server","out" -> true;
            case "client","in" -> false;
            default -> throw new IllegalArgumentException("Expected client or server");
        };
        Set<PacketType> selected=new LinkedHashSet<>();
        for (String token:range.split(",")) {
            int low=-1,high=-1;
            if (token.matches("[0-9]+(-[0-9]+)?")) {
                String[] pair=token.split("-");
                low=Integer.parseInt(pair[0]); high=Integer.parseInt(pair[pair.length-1]);
            }
            if (!server && low<=1 && high>=1) selected.add(PacketType.Play.Client.USE_ENTITY);
            if (!server && token.equalsIgnoreCase("BLOCK_PLACE")) selected.add(PacketType.Play.Client.USE_ITEM_ON);
            for (var f:Frame.FORMATS) if (f.type().isServer()==server &&
                (token.equals("*") || token.equalsIgnoreCase(f.type().name()) || low<=f.id() && f.id()<=high))
                selected.add(f.type());
        }
        if (selected.isEmpty()) throw new IllegalArgumentException("No matching packet");
        return selected;
    }
    static String range(String[] args,int start,int stop) {
        if (start>=stop) return "*";
        String joined=String.join(" ",Arrays.copyOfRange(args,start,stop)).trim().replaceAll("\\s*-\\s*","-");
        return joined.replaceAll("\\s+",",");
    }
    private void refresh() {
        if (monitor!=null) manager.removePacketListener(monitor);
        if (watched.isEmpty()) return;
        monitor=new PacketAdapter(plugin,ListenerPriority.MONITOR,Set.copyOf(watched),ListenerOptions.ASYNC) {
            public void onPacketReceiving(PacketEvent e) { log(e); }
            public void onPacketSending(PacketEvent e) { log(e); }
        };
        manager.addPacketListener(monitor);
    }
    private void log(PacketEvent e) {
        if (!filters.isEmpty() && filters.values().stream().noneMatch(f->f.matches(e))) return;
        String fields="";
        if (detailed.contains(e.getPacketType())) fields=e.getPacket().getModifier().getFields().stream()
            .map(f->f.getField().getName()+":"+f.getField().getType().getSimpleName()).collect(Collectors.joining(", "," [","]"));
        plugin.getLogger().info(e.getPacketType().getSender()+" "+e.getPacket().getId()+" "+e.getPacketType().name()+
            (e.isCancelled()?" cancelled":"")+fields);
    }
    private static String describe(Set<PacketType> packets) {
        return packets.stream().sorted(Comparator.comparingInt(t->Frame.format(t).id()))
            .map(t->Frame.format(t).id()+" "+t.name()).collect(Collectors.joining(", "));
    }
    public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if (!sender.hasPermission("protocol.admin")) return true;
        String action=args.length==0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        try {
            switch (command.getName().toLowerCase(Locale.ROOT)) {
                case "protocol" -> {
                    switch (action) {
                        case "listeners" -> {
                            sender.sendMessage(manager.getPacketListeners().size()+" listeners");
                            for (var listener:manager.getPacketListeners()) sender.sendMessage(listener.getPlugin().getName()+" "+listener.getClass().getName());
                        }
                        case "reload","config" -> { plugin.reloadConfig(); sender.sendMessage("Configuration reloaded"); }
                        case "version","list","check" -> sender.sendMessage("ProtocolLib "+plugin.getDescription().getVersion()+
                            " / Minecraft 26.4.1 (779) / "+Frame.FORMATS.size()+" packet formats");
                        default -> sender.sendMessage("/protocol version|listeners|config");
                    }
                }
                case "packet" -> {
                    if (action.equals("list")) { sender.sendMessage("Listening: "+describe(watched)); return true; }
                    if (args.length<2) return false;
                    boolean detail=args[args.length-1].equalsIgnoreCase("detailed");
                    Set<PacketType> types=select(args[1],range(args,2,args.length-(detail?1:0)));
                    switch (action) {
                        case "add" -> { watched.addAll(types); if (detail) detailed.addAll(types); refresh(); }
                        case "remove" -> { watched.removeAll(types); detailed.removeAll(types); refresh(); }
                        case "names" -> {}
                        default -> { return false; }
                    }
                    sender.sendMessage(describe(types));
                }
                case "filter" -> {
                    if (action.equals("add") && args.length>=3) {
                        if (args[2].matches("(?i)client|server|in|out")) {
                            filters.put(args[1],new Filter(select(args[2],args.length>3 ? args[3] : "*"),args.length>4 ? args[4] : null));
                        } else {
                            String range=range(args,2,args.length);
                            Set<PacketType> types=new LinkedHashSet<>();
                            for (String side:List.of("client","server")) {
                                try { types.addAll(select(side,range)); }
                                catch (IllegalArgumentException ignored) {}
                            }
                            if (types.isEmpty()) throw new IllegalArgumentException("No matching packet");
                            filters.put(args[1],new Filter(types,null));
                        }
                    } else if (action.equals("remove") && args.length==2) filters.remove(args[1]);
                    else if (!action.equals("list")) {
                        sender.sendMessage("/filter add <name> <client|server> <id[-id]|type> [player] | remove <name> | list");
                        return true;
                    }
                    sender.sendMessage("Filters: "+String.join(", ",filters.keySet()));
                }
                default -> { return false; }
            }
        } catch (IllegalArgumentException ex) { sender.sendMessage(ex.getMessage()); }
        return true;
    }
}
