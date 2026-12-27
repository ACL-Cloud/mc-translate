package com.mojang.authlib.properties;

import com.google.common.collect.ForwardingMultimap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import java.lang.reflect.Type;

public class PropertyMap extends ForwardingMultimap<String, Property> {
    private final Multimap<String, Property> properties;
    // The only one there is: plugins take the first they find.
    public PropertyMap(Multimap<String, Property> of) { properties = of; }
    @Override protected Multimap<String, Property> delegate() { return properties; }

    /** A list of {name, value, signature}, or an object of lists of values. */
    public static class Serializer implements JsonSerializer<PropertyMap>, JsonDeserializer<PropertyMap> {
        @Override public PropertyMap deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
            PropertyMap out = new PropertyMap(LinkedHashMultimap.create());
            if (json instanceof JsonObject o) o.asMap().forEach((name, values) -> values.getAsJsonArray().forEach(v -> out.put(name, new Property(name, v.getAsString()))));
            else if (json instanceof JsonArray a) for (JsonElement e : a) {
                JsonObject p = e.getAsJsonObject();
                String name = p.get("name").getAsString();
                out.put(name, new Property(name, p.get("value").getAsString(), p.has("signature") ? p.get("signature").getAsString() : null));
            }
            return out;
        }
        @Override public JsonElement serialize(PropertyMap map, Type type, JsonSerializationContext context) {
            JsonArray out = new JsonArray();
            for (Property p : map.values()) {
                JsonObject o = new JsonObject();
                o.addProperty("name", p.name());
                o.addProperty("value", p.value());
                if (p.hasSignature()) o.addProperty("signature", p.signature());
                out.add(o);
            }
            return out;
        }
    }
}
