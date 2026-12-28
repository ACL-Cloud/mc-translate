package io.papermc.paper.commands;

import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/** Runs commands for a plugin that wants to read what they answer. Plugins look for this name. */
public final class FeedbackForwardingSender extends org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock {
    private final Consumer<? super Component> said;
    public FeedbackForwardingSender(Consumer<? super Component> said) { this.said = said; }
    @Override public String getName() { return "FeedbackForwardingSender"; }
    @Override public Component name() { return Component.text(getName()); }
    @Override public void sendMessage(Component m) { said.accept(m); }
    @Override public void sendRawMessage(String m) { said.accept(LegacyComponentSerializer.legacySection().deserialize(m)); }
    @Override public void sendMessage(String m) { sendRawMessage(m); }
}
