package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropFertilizeHandler")
@ZenDoc("Callback interface for CropFertilizeEvent listeners.")
@FunctionalInterface
public interface CropFertilizeHandler {
    @ZenDoc("Handles a crop fertilization event.")
    void handle(CropFertilizeEvent event);
}
