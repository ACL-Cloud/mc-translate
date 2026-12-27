package com.comphenix.protocol.wrappers;

import com.google.gson.JsonElement;

public class WrappedComponentStyle extends AbstractWrapper {
    public WrappedComponentStyle(Object handle) { super(JsonElement.class); setHandle(handle); }
    public JsonElement getJson() { return (JsonElement)handle; }
    public static WrappedComponentStyle fromJson(JsonElement json) { return new WrappedComponentStyle(json); }
}
