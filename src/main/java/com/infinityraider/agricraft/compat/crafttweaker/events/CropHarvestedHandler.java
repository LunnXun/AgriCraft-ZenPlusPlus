package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestedHandler")
@ZenDoc("Callback interface for CropHarvestedEvent listeners.")
@FunctionalInterface
public interface CropHarvestedHandler {
    @ZenDoc("Handles a post-harvest crop event.")
    void handle(CropHarvestedEvent event);
}
