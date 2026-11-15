package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriMutation;

final class MutationData {
    String id;
    double chance;
    String child;
    String parent1;
    String parent2;
    String path;
    boolean enabled;

    static MutationData defaults(String id) {
        MutationData data = new MutationData();
        data.id = id;
        data.chance = 0.5;
        data.child = null;
        data.parent1 = null;
        data.parent2 = null;
        String path = id.replace(':', '/');
        data.path = "crafttweaker/" + (path.endsWith("_mutation") ? path : path + "_mutation") + ".json";
        data.enabled = true;
        return data;
    }

    static MutationData from(AgriMutation source) {
        MutationData data = new MutationData();
        data.id = source.getId();
        data.chance = source.getChance();
        data.child = source.getChildId();
        data.parent1 = source.getParent1Id();
        data.parent2 = source.getParent2Id();
        data.path = source.getPath();
        data.enabled = source.isEnabled();
        return data;
    }

    MutationData copy() {
        MutationData copy = new MutationData();
        copy.id = id;
        copy.chance = chance;
        copy.child = child;
        copy.parent1 = parent1;
        copy.parent2 = parent2;
        copy.path = path;
        copy.enabled = enabled;
        return copy;
    }

    AgriMutation toMutation() {
        return new AgriMutation(id, chance, child, parent1, parent2, path, enabled);
    }
}
