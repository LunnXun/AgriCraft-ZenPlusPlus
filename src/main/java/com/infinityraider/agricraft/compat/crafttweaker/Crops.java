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
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.Crops")
@ZenDoc("Entry point for registering global runtime crop event callbacks during startup.")
public final class Crops {
    private Crops() {
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired before any seed is planted on crop sticks.")
    public static void onPlant(CropPlantHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.PLANT, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired when a player right-clicks a crop.")
    public static void onInteract(CropInteractHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.INTERACT, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired before fertilizer is applied to a crop.")
    public static void onFertilize(CropFertilizeHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.FERTILIZE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired before a crop attempts to grow.")
    public static void onGrowthCheck(CropGrowthCheckHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.GROWTH_CHECK, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired after a crop advances in growth stage.")
    public static void onGrown(CropGrownHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.GROWN, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired before a crop is harvested.")
    public static void onHarvestPrepare(CropHarvestPrepareHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.HARVEST_PREPARE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired after a crop has been harvested.")
    public static void onHarvested(CropHarvestedHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.HARVESTED, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }

    @ZenMethod
    @ZenDoc("Registers a global callback fired when a plant is removed from crop sticks.")
    public static void onRemove(CropRemoveHandler handler) {
        CropEventRegistry.INSTANCE.submitGlobal(CropEventRegistry.EventKind.REMOVE, handler,
                CraftTweakerAPI.getScriptFileAndLine());
    }
}
