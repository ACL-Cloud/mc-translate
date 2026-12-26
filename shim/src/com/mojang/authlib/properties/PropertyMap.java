package com.mojang.authlib.properties;

import com.google.common.collect.ForwardingMultimap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;

public class PropertyMap extends ForwardingMultimap<String, Property> {
    private final Multimap<String, Property> properties;
    public PropertyMap() { this(LinkedHashMultimap.create()); }
    public PropertyMap(Multimap<String, Property> of) { properties = of; }
    @Override protected Multimap<String, Property> delegate() { return properties; }
}
