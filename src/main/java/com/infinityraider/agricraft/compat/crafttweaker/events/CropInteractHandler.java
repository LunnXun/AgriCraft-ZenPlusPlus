package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropInteractHandler")
@FunctionalInterface
public interface CropInteractHandler {
    void handle(CropInteractEvent event);
}
