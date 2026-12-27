package net.minecraft.network.protocol.game;

import com.comphenix.protocol.wrappers.WrappedChatComponent;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import java.util.*;

class ClientboundCommandSuggestionsPacket implements Frame {
    public int id,start,length;
    public List<Suggestion> suggestions=new ArrayList<>();
    public void transfer(Wire w) {
        id=w.v(id); start=w.v(start); length=w.v(length);
        int n=w.count(suggestions.size());
        if (w.read) {
            var range=StringRange.between(start,start+length);
            for (int i=0;i<n;i++) {
                String text=w.str(null);
                var tooltip=w.optional(null);
                suggestions.add(new Suggestion(range,text,tooltip==null ? null : (Message)tooltip.getHandle()));
            }
        } else for (Suggestion s:suggestions) {
            w.str(s.getText());
            Message tooltip=s.getTooltip();
            w.optional(tooltip instanceof net.minecraft.network.chat.Component c ? WrappedChatComponent.fromHandle(c) : tooltip==null ? null : WrappedChatComponent.fromText(tooltip.getString()));
        }
    }
}
class ClientboundCommandsPacket implements Frame {
    public List<Node> nodes=new ArrayList<>();
    public int root;
    static class Node {
        public int flags;
        public List<Integer> children=new ArrayList<>();
        public int redirect;
        public String name="";
        public int parser,options;
        public long min,max;
        public String registry="";
        public int suggestions;
        void transfer(Wire w) {
            flags=w.u(flags);
            ClientboundRemoveEntitiesPacket.ids(w,children);
            if ((flags&8)!=0) redirect=w.v(redirect);
            if ((flags&3)!=0) name=w.str(name);
            if ((flags&3)==2) {
                parser=w.v(parser);
                switch (parser) {
                    case 11,15,24,29,58 -> {
                        options=w.u(options);
                        boolean wide=parser==11 || parser==29;
                        if ((options&1)!=0) min=wide ? w.l(min) : w.i((int)min);
                        if ((options&2)!=0) max=wide ? w.l(max) : w.i((int)max);
                    }
                    case 12,48,60,61 -> options=w.u(options);
                    case 43,45,46 -> registry=w.str(registry);
                    case 7,8,30,31,32,50 -> options=w.v(options);
                }
            }
            if ((flags&16)!=0) suggestions=w.v(suggestions);
        }
    }
    public void transfer(Wire w) {
        int n=w.count(nodes.size());
        for (int i=0;i<n;i++) {
            Node node=w.read ? new Node() : nodes.get(i);
            node.transfer(w); if (w.read) nodes.add(node);
        }
        root=w.v(root);
    }
}

class ClientboundCustomChatCompletionsPacket implements Frame {
    public int action;
    public List<String> entries=new ArrayList<>();
    public void transfer(Wire w) {
        action=w.v(action);
        int n=w.count(entries.size());
        if (w.read) for (int i=0;i<n;i++) entries.add(w.str(null));
        else entries.forEach(w::str);
    }
}
