package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;

public final class ScriptRegistries {
    private ScriptRegistries() { }

    public static void applyCoreData() {
        SoilScriptRegistry.INSTANCE.apply(AgriCore.getSoils(), false);
        PlantScriptRegistry.INSTANCE.apply(AgriCore.getPlants(), false);
        MutationScriptRegistry.INSTANCE.apply(AgriCore.getMutations(), false);
        CropEventRegistry.INSTANCE.applyGlobal(false);
    }

    public static void applyFertilizersAndClose() {
        FertilizerScriptRegistry.INSTANCE.apply(true);
    }
}
