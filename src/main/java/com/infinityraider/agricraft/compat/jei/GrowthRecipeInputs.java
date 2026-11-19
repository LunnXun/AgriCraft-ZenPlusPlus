package com.infinityraider.agricraft.compat.jei;

import com.infinityraider.agricraft.api.v1.requirement.IGrowthRequirement;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

public final class GrowthRecipeInputs {
    private GrowthRecipeInputs() { }

    public static List<ItemStack> soils(IGrowthRequirement requirement) {
        return requirement.getSoils().stream()
                .flatMap(soil -> soil.getVarients().stream())
                .flatMap(GrowthRecipeInputs::matchingBlocks)
                .collect(Collectors.toList());
    }

    public static List<ItemStack> condition(IGrowthRequirement requirement) {
        return requirement.getConditionStack()
                .map(stack -> matchingBlocks(stack).collect(Collectors.toList()))
                .orElseGet(Collections::emptyList);
    }

    private static Stream<ItemStack> matchingBlocks(FuzzyStack matcher) {
        ItemStack representative = matcher.toStack();
        return matcher.getOreName().map(name -> OreDictionary.getOres(name, false).stream()
                        .filter(stack -> !stack.isEmpty() && Block.getBlockFromItem(stack.getItem()) != Blocks.AIR)
                        .filter(matcher::equals)
                        .map(stack -> {
                            ItemStack copy = stack.copy();
                            copy.setCount(representative.getCount());
                            return copy;
                        }))
                .orElseGet(() -> Stream.of(representative));
    }
}
