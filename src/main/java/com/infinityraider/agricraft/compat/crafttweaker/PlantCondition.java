package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriCondition;
import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import stanhebben.zenscript.annotations.ZenClass;

@ZenRegister
@ZenClass("mods.agricraft.PlantCondition")
@ZenDoc("Immutable relative-box block growth condition created via Plants.condition(...).")
public final class PlantCondition {
    private final PlantStack stack;
    private final int amount;
    private final int minX, minY, minZ, maxX, maxY, maxZ;

    PlantCondition(PlantStack stack, int amount, int x1, int y1, int z1, int x2, int y2, int z2) {
        this.stack = stack;
        this.amount = amount;
        minX = Math.min(x1, x2);
        minY = Math.min(y1, y2);
        minZ = Math.min(z1, z2);
        maxX = Math.max(x1, x2);
        maxY = Math.max(y1, y2);
        maxZ = Math.max(z1, z2);
    }

    AgriCondition resolve() {
        long width = (long) maxX - minX + 1;
        long height = (long) maxY - minY + 1;
        long depth = (long) maxZ - minZ + 1;
        if (stack == null || amount < 1 || width > Integer.MAX_VALUE || height > Integer.MAX_VALUE / width
                || depth > Integer.MAX_VALUE / (width * height) || width * height * depth < amount) {
            throw new IllegalArgumentException("Invalid condition stack, block count, or range");
        }
        AgriStack value = stack.resolve();
        return new AgriCondition(amount, minX, minY, minZ, maxX, maxY, maxZ,
                value.getItem(), value.getMeta(), value.isIgnoreMeta(), value.isUseOreDict(),
                value.getTags(), value.getIgnoreTags());
    }
}
