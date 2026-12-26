package net.minecraft.network;

import io.netty.buffer.ByteBuf;

/** Buffer with the text and number formats of the game. */
public class FriendlyByteBuf {
    private final ByteBuf source;
    public FriendlyByteBuf(ByteBuf source) { this.source = source; }
    public ByteBuf unwrap() { return source; }
}
