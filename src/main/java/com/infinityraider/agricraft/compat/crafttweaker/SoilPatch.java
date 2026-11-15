package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class SoilPatch {
    final String id;
    final boolean create;
    final List<Consumer<List<AgriStack>>> variantOperations = new ArrayList<>();
    String name;
    Boolean enabled;
    String origin;

    SoilPatch(String id, boolean create) {
        this.id = id;
        this.create = create;
    }

    SoilData apply(SoilData source) {
        SoilData data = source.copy();
        data.id = id;
        String path = id.replace(':', '/');
        data.path = "crafttweaker/" + (path.endsWith("_soil") ? path : path + "_soil") + ".json";
        if (name != null) data.name = name;
        if (enabled != null) data.enabled = enabled;
        List<AgriStack> variants = new ArrayList<>(data.variants);
        variantOperations.forEach(operation -> operation.accept(variants));
        data.variants = variants;
        return data;
    }
}
