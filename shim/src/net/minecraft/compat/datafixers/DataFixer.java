package com.mojang.datafixers;

import com.mojang.serialization.Dynamic;

public interface DataFixer {
    Dynamic<?> update(DSL.TypeReference type, Dynamic<?> input, int from, int to);
}
