package net.minecraft.commands.arguments;

/** Command libraries look for this type to make the client complete player names. */
public abstract class SerializableArgument {
    public abstract com.mojang.brigadier.arguments.ArgumentType<?> toBrigadier();
}
