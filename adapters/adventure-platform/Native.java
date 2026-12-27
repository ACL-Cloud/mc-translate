package ROOT.adventure.platform.bukkit;

import ROOT.adventure.text.Component;
import ROOT.adventure.text.serializer.gson.GsonComponentSerializer;

final class Native {
    private Native() {}

    static net.kyori.adventure.text.Component text(Component c) {
        return net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(GsonComponentSerializer.gson().serialize(c));
    }
}
