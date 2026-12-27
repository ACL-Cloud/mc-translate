package net.minecraft.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

public final class DimensionArgument implements ArgumentType<String> {
    public static DimensionArgument dimension() { return new DimensionArgument(); }
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start=reader.getCursor();
        while (reader.canRead() && !Character.isWhitespace(reader.peek())) reader.skip();
        if (reader.getCursor()==start) throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.readerExpectedSymbol().createWithContext(reader,"dimension");
        return reader.getString().substring(start,reader.getCursor());
    }
}
