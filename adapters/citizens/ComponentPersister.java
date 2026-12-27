package net.citizensnpcs.api.persistence;

import clib.net.kyori.adventure.text.Component;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.citizensnpcs.api.util.DataKey;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

public final class ComponentPersister implements Persister<Component> {
    public Component create(DataKey key) {
        byte[] bytes = Base64.getDecoder().decode(key.getString(""));
        var value = GsonComponentSerializer.gson().deserialize(new String(bytes, StandardCharsets.UTF_8));
        return () -> value;
    }
    public void save(Component component, DataKey key) {
        String json = GsonComponentSerializer.gson().serialize(component.value());
        key.setString("", Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
    }
}
