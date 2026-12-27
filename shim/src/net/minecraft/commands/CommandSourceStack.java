package net.minecraft.commands;

import org.bukkit.command.CommandSender;

/** Command libraries take the sender from this type. */
public abstract class CommandSourceStack implements io.papermc.paper.command.brigadier.CommandSourceStack
{
	public CommandSender getBukkitSender()
	{
		return getSender();
	}
}
