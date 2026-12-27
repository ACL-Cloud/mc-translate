package ROOT.cloud.bukkit.internal;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import java.util.concurrent.CompletableFuture;
import org.bukkit.NamespacedKey;

/** The command library Cloud asks the game for its own argument classes; these stand for them, over the argument types of Paper. */
public final class MinecraftArgumentTypes {
    private MinecraftArgumentTypes() {}

    public static Class<? extends ArgumentType<?>> getClassByKey(NamespacedKey key) {
        return switch (key.getKey()) {
            case "uuid" -> Id.class;
            case "resource_location", "item_enchantment" -> Name.class;
            case "item_stack" -> Item.class;
            case "item_predicate" -> ItemTest.class;
            case "block_predicate" -> BlockTest.class;
            case "entity" -> Selector.class;
            case "vec3" -> Position.class;
            case "vec2" -> Column.class;
            default -> throw new IllegalArgumentException(key.toString());
        };
    }

    private abstract static class Argument implements ArgumentType<Object> {
        private final ArgumentType<?> type;
        Argument(ArgumentType<?> type) { this.type = type; }
        @Override public Object parse(StringReader in) throws CommandSyntaxException { return type.parse(in); }
        @Override public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> c, SuggestionsBuilder b) { return type.listSuggestions(c, b); }
    }

    public static final class Id extends Argument { public Id() { super(ArgumentTypes.uuid()); } }
    public static final class Name extends Argument { public Name() { super(ArgumentTypes.namespacedKey()); } }
    public static final class Item extends Argument { public Item() { super(ArgumentTypes.itemStack()); } }
    public static final class ItemTest extends Argument { public ItemTest() { super(ArgumentTypes.itemPredicate()); } }
    public static final class BlockTest extends Argument { public BlockTest() { super(ArgumentTypes.blockInWorldPredicate()); } }
    public static final class Position extends Argument { public Position(boolean center) { super(ArgumentTypes.finePosition(center)); } }
    public static final class Column extends Argument { public Column(boolean center) { super(ArgumentTypes.columnFinePosition(center)); } }
    public static final class Selector extends Argument {
        public Selector(boolean single, boolean players) {
            super(players ? single ? ArgumentTypes.player() : ArgumentTypes.players() : single ? ArgumentTypes.entity() : ArgumentTypes.entities());
        }
    }
}
