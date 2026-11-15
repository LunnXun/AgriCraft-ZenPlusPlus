package com.infinityraider.agricraft.compat.crafttweaker;

final class FertilizerPatch {
    final String id;
    PlantStack item;
    boolean growthTick;
    boolean canTriggerMutation;
    int consume;
    String particle;
    String origin;

    FertilizerPatch(String id) {
        this.id = id;
        this.consume = 1;
        this.particle = "bonemeal";
    }
}
