package com.infinityraider.agricraft.compat.crafttweaker.events;

import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@FunctionalInterface
@ZenRegister
@ZenClass("mods.agricraft.events.CropGrownHandler")
public interface CropGrownHandler {
    void handle(CropGrownEvent event);
}
