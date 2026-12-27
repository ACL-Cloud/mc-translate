package net.minecraft.commands.arguments;

import com.mojang.brigadier.arguments.ArgumentType;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;

public class EntityArgument extends SerializableArgument {
    private final boolean single, playersOnly;

    public EntityArgument(boolean single, boolean playersOnly) { this.single = single; this.playersOnly = playersOnly; }

    @Override public ArgumentType<?> toBrigadier() {
        return playersOnly ? single ? ArgumentTypes.player() : ArgumentTypes.players() : single ? ArgumentTypes.entity() : ArgumentTypes.entities();
    }
}
