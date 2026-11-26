/*
 * AgriCraft Crop Mutation JEI Recipe Wrapper
 */
package com.infinityraider.agricraft.compat.jei.produce;

import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.compat.jei.GrowthRecipeInputs;
import com.infinityraider.agricraft.core.JsonPlant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.BlankRecipeWrapper;
import net.minecraft.item.ItemStack;

/**
 *
 *
 */
public class ProduceRecipeWrapper extends BlankRecipeWrapper {

    private final List<List<ItemStack>> input;
    private final List<ItemStack> output;
    private final List<JsonPlant.PossibleProductInfo> productInfos;

    public ProduceRecipeWrapper(IAgriPlant recipe) {
        // Allocate Lists
        input = new ArrayList<>();
        output = new ArrayList<>();

        // Fill Output List
        if (recipe instanceof JsonPlant) {
            productInfos = ((JsonPlant) recipe).getPossibleProductInfos();
            productInfos.forEach(info -> output.add(info.getStack()));
        } else {
            productInfos = Collections.emptyList();
            recipe.getPossibleProducts(output::add);
        }

        // Add Seed to Input List
        input.add(Collections.singletonList(recipe.getSeed()));

        // Add Required Soil to Input List
        input.add(GrowthRecipeInputs.soils(recipe.getGrowthRequirement()));

        // Add Representative Growth Requirement Stack to Input List
        input.add(GrowthRecipeInputs.condition(recipe.getGrowthRequirement()));
    }

    @Nullable
    public JsonPlant.PossibleProductInfo getProductInfo(int outputIndex) {
        return outputIndex >= 0 && outputIndex < productInfos.size() ? productInfos.get(outputIndex) : null;
    }

    @Override
    public void getIngredients(IIngredients ingredients) {
        // Set Inputs
        ingredients.setInputLists(ItemStack.class, input);

        // Set Outputs
        ingredients.setOutputs(ItemStack.class, output);
    }

}
