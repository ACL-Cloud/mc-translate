package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.wrappers.EnumWrappers.*;

public class WrappedTeamParameters extends AbstractWrapper {
    private record Settings(WrappedChatComponent display,WrappedChatComponent prefix,WrappedChatComponent suffix,
                            TeamVisibility visibility,TeamCollisionRule collision,ChatFormatting color,int options) {}
    public static Class<?> getNmsClassOrThrow() { return Settings.class; }
    public static boolean isSupported() { return true; }
    public WrappedTeamParameters(Object handle) { super(Settings.class); setHandle(handle); }
    private Settings data() { return (Settings)handle; }
    public WrappedChatComponent getDisplayName() { return data().display; }
    public WrappedChatComponent getPrefix() { return data().prefix; }
    public WrappedChatComponent getSuffix() { return data().suffix; }
    public TeamVisibility getNametagVisibility() { return data().visibility; }
    public TeamCollisionRule getCollisionRule() { return data().collision; }
    public ChatFormatting getColor() { return data().color; }
    public int getOptions() { return data().options; }
    public static Builder newBuilder() { return new Builder(); }
    public static Builder newBuilder(WrappedTeamParameters p) {
        return p==null ? newBuilder() : newBuilder().displayName(p.getDisplayName()).prefix(p.getPrefix()).suffix(p.getSuffix())
            .nametagVisibility(p.getNametagVisibility()).collisionRule(p.getCollisionRule()).color(p.getColor()).options(p.getOptions());
    }
    public static class Builder {
        private Builder() {}
        private WrappedChatComponent display,prefix,suffix;
        private TeamVisibility visibility=TeamVisibility.ALWAYS;
        private TeamCollisionRule collision=TeamCollisionRule.ALWAYS;
        private ChatFormatting color=ChatFormatting.RESET;
        private int options;
        public Builder displayName(WrappedChatComponent v) { display=v; return this; }
        public Builder prefix(WrappedChatComponent v) { prefix=v; return this; }
        public Builder suffix(WrappedChatComponent v) { suffix=v; return this; }
        public Builder nametagVisibility(TeamVisibility v) { visibility=v; return this; }
        public Builder nametagVisibility(String v) { return nametagVisibility(TeamVisibility.fromName(v)); }
        public Builder collisionRule(TeamCollisionRule v) { collision=v; return this; }
        public Builder collisionRule(String v) { return collisionRule(TeamCollisionRule.fromName(v)); }
        public Builder color(ChatFormatting v) { color=v; return this; }
        public Builder options(int v) { options=v; return this; }
        public WrappedTeamParameters build() {
            return new WrappedTeamParameters(new Settings(display,prefix,suffix,visibility,collision,color,options));
        }
    }
}
