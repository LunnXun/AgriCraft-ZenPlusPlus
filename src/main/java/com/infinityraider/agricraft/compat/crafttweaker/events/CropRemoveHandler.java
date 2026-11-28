package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropRemoveHandler")
@ZenDoc("Callback interface for CropRemoveEvent listeners.")
@FunctionalInterface
public interface CropRemoveHandler {
    @ZenDoc("Handles a crop removal event.")
    void handle(CropRemoveEvent event);
}
