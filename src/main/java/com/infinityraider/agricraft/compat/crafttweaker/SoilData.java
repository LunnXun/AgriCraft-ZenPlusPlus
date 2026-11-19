package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.plant.AgriStack;
import java.util.ArrayList;
import java.util.List;

final class SoilData {
    String id;
    String name;
    List<AgriStack> variants;
    String path;
    boolean enabled;

    static SoilData defaults(String id) {
        SoilData data = from(new AgriSoil());
        data.id = id;
        data.name = id;
        data.variants.clear();
        String path = id.replace(':', '/');
        data.path = "crafttweaker/" + (path.endsWith("_soil") ? path : path + "_soil") + ".json";
        data.enabled = true;
        return data;
    }

    static SoilData from(AgriSoil source) {
        SoilData data = new SoilData();
        data.id = source.getId();
        data.name = source.getDefaultName();
        data.variants = new ArrayList<>();
        source.getVarientStacks().forEach(stack -> data.variants.add(copyStack(stack)));
        data.path = source.getPath();
        data.enabled = source.isEnabled();
        return data;
    }

    static AgriStack copyStack(AgriStack stack) {
        return new AgriStack(stack.getItem(), stack.getMeta(), stack.isIgnoreMeta(), stack.isUseOreDict(),
                stack.getTags(), new ArrayList<>(stack.getIgnoreTags()));
    }

    SoilData copy() {
        SoilData copy = new SoilData();
        copy.id = id;
        copy.name = name;
        copy.variants = new ArrayList<>();
        variants.forEach(stack -> copy.variants.add(copyStack(stack)));
        copy.path = path;
        copy.enabled = enabled;
        return copy;
    }

    AgriSoil toSoil() {
        List<AgriStack> stacks = new ArrayList<>();
        variants.forEach(stack -> stacks.add(copyStack(stack)));
        return new AgriSoil(id, name, stacks, path, enabled);
    }
}
