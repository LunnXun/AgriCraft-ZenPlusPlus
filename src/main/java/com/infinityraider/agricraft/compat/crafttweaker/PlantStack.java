package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.oredict.OreDictionary;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.PlantStack")
@ZenDoc("Configurable static item or ore-dictionary matcher used for seeds, products, conditions, soils, and block counting.")
public final class PlantStack {
    private final IIngredient ingredient;
    private Boolean ignoreMeta;
    private boolean useOreDict;
    private List<String> ignoreTags = new ArrayList<>();

    PlantStack(IIngredient ingredient) {
        this.ingredient = ingredient;
    }

    public static PlantStack of(IIngredient ingredient) {
        return new PlantStack(ingredient);
    }

    public AgriStack resolveStack() {
        return resolve();
    }

    @ZenMethod
    @ZenDoc("Sets whether item metadata/damage is ignored when matching.")
    public PlantStack ignoreMeta(boolean value) {
        ignoreMeta = value;
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets whether ore dictionary matching is enabled for this stack.")
    public PlantStack useOreDict(boolean value) {
        useOreDict = value;
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets NBT tag keys to ignore when matching (pass \"*\" to ignore all NBT tags).")
    public PlantStack ignoreTags(String... keys) {
        if (keys == null || Arrays.asList(keys).contains(null)) {
            throw new IllegalArgumentException("Ignored NBT keys must not contain null");
        }
        ignoreTags = new ArrayList<>(Arrays.asList(keys));
        return this;
    }

    AgriStack resolve() {
        if (ingredient == null || ingredient.hasTransformers() || ingredient.hasNewTransformers()) {
            throw new IllegalArgumentException("Only static IItemStack and IOreDictEntry inputs are supported");
        }
        if (ingredient instanceof IOreDictEntry) {
            String name = ((IOreDictEntry) ingredient).getName();
            if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Empty ore dictionary name");
            return new AgriStack("oredict:" + name, 0, true, true, "", new ArrayList<>(ignoreTags));
        }
        if (!(ingredient instanceof IItemStack) || !(ingredient.getInternal() instanceof ItemStack)) {
            throw new IllegalArgumentException("Only static IItemStack and IOreDictEntry inputs are supported");
        }
        ItemStack stack = ((ItemStack) ingredient.getInternal()).copy();
        if (stack.isEmpty()) throw new IllegalArgumentException("Empty item stack");
        ResourceLocation id = stack.getItem().getRegistryName();
        if (id == null) throw new IllegalArgumentException("Unregistered item");
        boolean wildcard = stack.getMetadata() == OreDictionary.WILDCARD_VALUE;
        return new AgriStack(id.toString(), stack.getMetadata(), ignoreMeta == null ? wildcard : ignoreMeta,
                useOreDict, stack.hasTagCompound() ? stack.getTagCompound().toString() : "",
                new ArrayList<>(ignoreTags));
    }
}
