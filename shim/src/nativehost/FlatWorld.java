package nativehost;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.bukkit.World;
import org.bukkit.WorldCreator;

/** The settings file of a world made of layers, in the format of the game. */
final class FlatWorld {
    private FlatWorld() {}

    private record Layer(String block, int height) {}

    static byte[] settings(WorldCreator c, boolean empty) {
        List<Layer> layers = new ArrayList<>();
        String biome = empty ? "minecraft:the_void" : "minecraft:plains";
        if (!empty) {
            JsonObject given = null;
            try { given = JsonParser.parseString(c.generatorSettings()).getAsJsonObject(); } catch (RuntimeException e) { /* Not given, or in the form of old versions. */ }
            if (given != null && given.has("layers")) {
                for (var x : given.getAsJsonArray("layers")) {
                    JsonObject l = x.getAsJsonObject();
                    layers.add(new Layer(l.get("block").getAsString(), l.has("height") ? l.get("height").getAsInt() : 1));
                }
                if (given.has("biome")) biome = given.get("biome").getAsString();
            } else layers = List.of(new Layer("minecraft:bedrock", 1), new Layer("minecraft:dirt", 2), new Layer("minecraft:grass_block", 1));
        }
        String dimension = c.environment() == World.Environment.NETHER ? "minecraft:the_nether" : c.environment() == World.Environment.THE_END ? "minecraft:the_end" : "minecraft:overworld";
        var bytes = new ByteArrayOutputStream();
        try (var o = new DataOutputStream(new GZIPOutputStream(bytes))) {
            o.writeByte(10); o.writeUTF("");
            tag(o, 10, "data");
            tag(o, 4, "seed"); o.writeLong(c.seed());
            tag(o, 1, "generate_structures"); o.writeByte(!empty && c.generateStructures() ? 1 : 0);
            tag(o, 1, "bonus_chest"); o.writeByte(0);
            tag(o, 10, "dimensions");
            tag(o, 10, dimension);
            tag(o, 8, "type"); o.writeUTF(dimension);
            tag(o, 10, "generator");
            tag(o, 8, "type"); o.writeUTF("minecraft:flat");
            tag(o, 10, "settings");
            tag(o, 8, "biome"); o.writeUTF(biome);
            tag(o, 1, "features"); o.writeByte(0);
            tag(o, 1, "lakes"); o.writeByte(0);
            tag(o, 9, "layers"); o.writeByte(10); o.writeInt(layers.size());
            for (Layer l : layers) {
                tag(o, 8, "block"); o.writeUTF(l.block);
                tag(o, 3, "height"); o.writeInt(l.height);
                o.writeByte(0);
            }
            if (empty) { tag(o, 9, "structure_overrides"); o.writeByte(8); o.writeInt(0); }
            for (int i = 0; i < 6; i++) o.writeByte(0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void tag(DataOutputStream o, int type, String name) throws IOException { o.writeByte(type); o.writeUTF(name); }
}
