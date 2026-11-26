package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestPrepareHandler")
@FunctionalInterface
public interface CropHarvestPrepareHandler {
    void handle(CropHarvestPrepareEvent event);
}
