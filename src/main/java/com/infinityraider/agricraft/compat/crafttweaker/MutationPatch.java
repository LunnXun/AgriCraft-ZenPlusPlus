package com.infinityraider.agricraft.compat.crafttweaker;

final class MutationPatch {
    final String id;
    final boolean create;
    String child;
    String parent1;
    String parent2;
    Double chance;
    Boolean enabled;
    String origin;

    MutationPatch(String id, boolean create) {
        this.id = id;
        this.create = create;
    }

    MutationData apply(MutationData source) {
        MutationData data = source.copy();
        data.id = id;
        String path = id.replace(':', '/');
        data.path = "crafttweaker/" + (path.endsWith("_mutation") ? path : path + "_mutation") + ".json";
        if (child != null) data.child = child;
        if (parent1 != null) data.parent1 = parent1;
        if (parent2 != null) data.parent2 = parent2;
        if (chance != null) data.chance = chance;
        if (enabled != null) data.enabled = enabled;
        return data;
    }
}
