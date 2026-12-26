package net.minecraft.network.protocol.login;

import java.util.UUID;
import net.minecraft.network.protocol.Packet;

public record ServerboundHelloPacket(String name, UUID profileId) implements Packet<Object> {}
