package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropPlantHandler")
@FunctionalInterface
public interface CropPlantHandler {
    void handle(CropPlantEvent event);
}
