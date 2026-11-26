package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestedHandler")
@FunctionalInterface
public interface CropHarvestedHandler {
    void handle(CropHarvestedEvent event);
}
