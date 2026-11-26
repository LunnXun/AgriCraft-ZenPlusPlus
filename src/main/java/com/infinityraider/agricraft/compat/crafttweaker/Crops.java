package com.infinityraider.agricraft.compat.crafttweaker;

import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveHandler;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Crops")
public final class Crops {
    private Crops() {
    }

    @ZenMethod
    public static void onPlant(CropPlantHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.PLANT, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onInteract(CropInteractHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.INTERACT, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onFertilize(CropFertilizeHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.FERTILIZE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onGrowthCheck(CropGrowthCheckHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.GROWTH_CHECK, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onGrown(CropGrownHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.GROWN, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onHarvestPrepare(CropHarvestPrepareHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.HARVEST_PREPARE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onHarvested(CropHarvestedHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.HARVESTED, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    public static void onRemove(CropRemoveHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.REMOVE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }
}
