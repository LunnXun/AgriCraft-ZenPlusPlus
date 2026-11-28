package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@FunctionalInterface
@ZenRegister
@ZenClass("mods.agricraft.events.CropGrownHandler")
@ZenDoc("Callback interface for CropGrownEvent listeners.")
public interface CropGrownHandler {
    @ZenDoc("Handles a post-growth crop event.")
    void handle(CropGrownEvent event);
}
