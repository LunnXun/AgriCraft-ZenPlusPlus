package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropInteractHandler")
@ZenDoc("Callback interface for CropInteractEvent listeners.")
@FunctionalInterface
public interface CropInteractHandler {
    @ZenDoc("Handles a crop right-click interaction event.")
    void handle(CropInteractEvent event);
}
