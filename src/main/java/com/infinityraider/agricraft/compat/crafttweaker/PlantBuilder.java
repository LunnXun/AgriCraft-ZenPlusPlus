package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.*;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveHandler;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IIngredient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.ResourceLocation;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.PlantBuilder")
@ZenDoc("Fluent builder for defining or modifying an AgriCraft plant during startup. Must finish with .register().")
public final class PlantBuilder {
    private final PlantPatch patch;
    private final List<Runnable> conversions = new ArrayList<>();
    private final PlantScriptRegistry registry;
    private boolean closed;
    private boolean valid = true;

    PlantBuilder(String id, boolean create) {
        this(id, create, PlantScriptRegistry.INSTANCE);
    }

    PlantBuilder(String id, boolean create, PlantScriptRegistry registry) {
        patch = new PlantPatch(id, create);
        this.registry = registry;
        if (id == null || !id.matches("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+") || id.contains("..")) {
            invalid("Plant id must be a lowercase identifier without parent directory segments");
        }
    }

    @ZenMethod
    @ZenDoc("Sets the plant display name.")
    public PlantBuilder name(String value) { if (text(value)) patch.plantName = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the seed display name.")
    public PlantBuilder seedName(String value) { if (text(value)) patch.seedName = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the default plant description.")
    public PlantBuilder description(String value) { if (text(value)) patch.description = value; return this; }

    @ZenMethod
    @ZenDoc("Adds or overrides a localized plant description for the given locale code (e.g. \"zh_cn\").")
    public PlantBuilder descriptionTranslation(String locale, String value) {
        if (text(locale) && text(value)) patch.translations.put(locale, value);
        return this;
    }

    @ZenMethod
    @ZenDoc("Clears all localized description translations.")
    public PlantBuilder clearDescriptionTranslations() {
        if (open()) {
            patch.clearTranslations = true;
            patch.translations.clear();
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Alias of addSeed(ingredient). Adds a seed item or ore-dict entry.")
    public PlantBuilder seed(IIngredient ingredient) { return addSeed(ingredient); }

    @ZenMethod
    @ZenDoc("Alias of addSeed(stack). Adds a configured PlantStack seed.")
    public PlantBuilder seed(PlantStack stack) { return addSeed(stack); }

    @ZenMethod
    @ZenDoc("Adds a seed item or ore-dict entry to this plant.")
    public PlantBuilder addSeed(IIngredient ingredient) { return addSeed(new PlantStack(ingredient)); }

    @ZenMethod
    @ZenDoc("Adds a configured PlantStack seed to this plant.")
    public PlantBuilder addSeed(PlantStack stack) {
        if (open()) conversions.add(() -> {
            AgriStack value = stack.resolve();
            patch.seedOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all seeds with the given item or ore-dict entries.")
    public PlantBuilder setSeeds(IIngredient... ingredients) {
        clearSeeds();
        if (ingredients == null) invalid("Seed array must not be null");
        else for (IIngredient ingredient : ingredients) addSeed(ingredient);
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all seeds with the given PlantStack entries.")
    public PlantBuilder setSeedStacks(PlantStack... stacks) {
        clearSeeds();
        if (stacks == null) invalid("Seed array must not be null");
        else for (PlantStack stack : stacks) addSeed(stack);
        return this;
    }

    @ZenMethod
    @ZenDoc("Removes all seed entries.")
    public PlantBuilder clearSeeds() {
        if (open()) conversions.add(() -> patch.seedOperations.add(List::clear));
        return this;
    }

    @ZenMethod
    @ZenDoc("Alias of addProduct(...). Adds a harvest product (1 <= min <= max, 0.0 <= chance <= 1.0).")
    public PlantBuilder product(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return addProduct(new PlantProduct(new PlantStack(ingredient), min, max, chance, required));
    }

    @ZenMethod
    @ZenDoc("Alias of addProduct(product). Adds a configured harvest product.")
    public PlantBuilder product(PlantProduct product) { return addProduct(product); }

    @ZenMethod
    @ZenDoc("Adds a harvest product with amount range [min, max], drop probability [0.0, 1.0], and required flag.")
    public PlantBuilder addProduct(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return product(ingredient, min, max, chance, required);
    }

    @ZenMethod
    @ZenDoc("Adds a configured PlantProduct to this plant.")
    public PlantBuilder addProduct(PlantProduct product) {
        if (!open()) return this;
        if (product == null) {
            invalid("Product must not be null");
            return this;
        }
        conversions.add(() -> {
            AgriProduct value = product.resolve();
            patch.productOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    @ZenDoc("Starts modifying the harvest product at the 0-based index. Return to this builder with .build().")
    public PlantProductModifier productAt(int index) {
        PlantProductModifier modifier = new PlantProductModifier(this);
        if (!open()) return modifier;
        if (index < 0) {
            invalid("Product index must be non-negative: " + index);
            return modifier;
        }
        conversions.add(() -> patch.productOperations.add(products -> modifier.applyAt(products, index)));
        return modifier;
    }

    @ZenMethod
    @ZenDoc("Starts modifying the unique harvest product matching the given product id. Return to this builder with .build().")
    public PlantProductModifier productById(String id) {
        PlantProductModifier modifier = new PlantProductModifier(this);
        if (!open()) return modifier;
        if (!validProductId(id)) return modifier;
        conversions.add(() -> patch.productOperations.add(products -> modifier.applyById(products, id)));
        return modifier;
    }

    @ZenMethod
    @ZenDoc("Starts modifying the unique harvest product matching the given ingredient. Return to this builder with .build().")
    public PlantProductModifier modifyProduct(IIngredient ingredient) {
        return modifyProduct(new PlantStack(ingredient));
    }

    @ZenMethod
    @ZenDoc("Starts modifying the unique harvest product matching the given PlantStack. Return to this builder with .build().")
    public PlantProductModifier modifyProduct(PlantStack stack) {
        PlantProductModifier modifier = new PlantProductModifier(this);
        if (!open()) return modifier;
        if (stack == null) {
            invalid("Product matcher must not be null");
            return modifier;
        }
        conversions.add(() -> {
            AgriStack query = stack.resolve();
            patch.productOperations.add(products -> modifier.applyByStack(products, query));
        });
        return modifier;
    }

    @ZenMethod
    @ZenDoc("Shortcut to set the drop probability [0.0, 1.0] of the product at the 0-based index.")
    public PlantBuilder setProductChance(int index, double chance) {
        return productAt(index).setChance(chance).build();
    }

    @ZenMethod
    @ZenDoc("Shortcut to set the drop probability [0.0, 1.0] of the product matching the given product id.")
    public PlantBuilder setProductChance(String id, double chance) {
        return productById(id).setChance(chance).build();
    }

    @ZenMethod
    @ZenDoc("Shortcut to set the drop probability [0.0, 1.0] of the product matching the given ingredient.")
    public PlantBuilder setProductChance(IIngredient ingredient, double chance) {
        return modifyProduct(ingredient).setChance(chance).build();
    }

    @ZenMethod
    @ZenDoc("Shortcut to set the drop probability [0.0, 1.0] of the product matching the given PlantStack.")
    public PlantBuilder setProductChance(PlantStack stack, double chance) {
        return modifyProduct(stack).setChance(chance).build();
    }

    @ZenMethod
    @ZenDoc("Replaces all harvest products with the given PlantProduct entries.")
    public PlantBuilder setProducts(PlantProduct... products) {
        clearProducts();
        if (products == null) invalid("Product array must not be null");
        else for (PlantProduct product : products) addProduct(product);
        return this;
    }

    @ZenMethod
    @ZenDoc("Removes all harvest products.")
    public PlantBuilder clearProducts() {
        if (open()) conversions.add(() -> patch.productOperations.add(List::clear));
        return this;
    }

    @ZenMethod
    @ZenDoc("Alias of addSoil(id). Adds an allowed soil id.")
    public PlantBuilder soil(String id) { return addSoil(id); }

    @ZenMethod
    @ZenDoc("Adds an allowed soil id for this plant.")
    public PlantBuilder addSoil(String id) {
        if (text(id) && !id.trim().isEmpty()) {
            patch.soilOperations.add(values -> values.add(id));
            patch.explicitSoils.add(id);
        }
        else if (id != null && id.trim().isEmpty()) invalid("Soil id must not be empty");
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all allowed soil ids for this plant.")
    public PlantBuilder setSoils(String... ids) {
        if (!open()) return this;
        if (ids == null || Arrays.asList(ids).contains(null)) {
            invalid("Soil ids must not contain null");
            return this;
        }
        final List<String> values = new ArrayList<>(Arrays.asList(ids));
        if (values.stream().anyMatch(String::isEmpty)) invalid("Soil id must not be empty");
        patch.explicitSoils.clear();
        patch.explicitSoils.addAll(values);
        patch.soilOperations.add(current -> {
            current.clear();
            current.addAll(values);
        });
        return this;
    }

    @ZenMethod
    @ZenDoc("Removes all allowed soils.")
    public PlantBuilder clearSoils() {
        if (open()) {
            patch.soilOperations.add(List::clear);
            patch.explicitSoils.clear();
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Alias of addCondition(...). Adds a relative-box block growth condition.")
    public PlantBuilder condition(IIngredient ingredient, int amount,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return addCondition(Plants.condition(ingredient, amount, minX, minY, minZ, maxX, maxY, maxZ));
    }

    @ZenMethod
    @ZenDoc("Alias of addCondition(condition). Adds a configured growth condition.")
    public PlantBuilder condition(PlantCondition condition) { return addCondition(condition); }

    @ZenMethod
    @ZenDoc("Adds a growth condition requiring at least 'amount' matching blocks in relative box [minX..maxX, minY..maxY, minZ..maxZ].")
    public PlantBuilder addCondition(IIngredient ingredient, int amount,
                                    int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return condition(ingredient, amount, minX, minY, minZ, maxX, maxY, maxZ);
    }

    @ZenMethod
    @ZenDoc("Adds a configured PlantCondition to this plant.")
    public PlantBuilder addCondition(PlantCondition condition) {
        if (open()) conversions.add(() -> {
            AgriCondition value = condition.resolve();
            patch.conditionOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    @ZenDoc("Replaces all growth conditions with the given entries.")
    public PlantBuilder setConditions(PlantCondition... conditions) {
        clearConditions();
        if (conditions == null) invalid("Condition array must not be null");
        else for (PlantCondition condition : conditions) addCondition(condition);
        return this;
    }

    @ZenMethod
    @ZenDoc("Removes all growth conditions.")
    public PlantBuilder clearConditions() {
        if (open()) conversions.add(() -> patch.conditionOperations.add(List::clear));
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets the minimum required light level (0-16).")
    public PlantBuilder minLight(int value) { if (open()) patch.minLight = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the maximum allowed light level (0-16).")
    public PlantBuilder maxLight(int value) { if (open()) patch.maxLight = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the base growth probability per growth tick (0.0 to 1.0).")
    public PlantBuilder growthChance(double value) { if (validChance(value)) patch.growthChance = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the extra growth probability per growth stat level (0.0 to 1.0).")
    public PlantBuilder growthBonus(double value) { if (validChance(value)) patch.growthBonus = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the total number of growth stages (1 to 64).")
    public PlantBuilder growthStages(int stages) {
        if (!open()) return this;
        if (stages < AgriPlant.MIN_GROWTH_STAGES || stages > AgriPlant.MAX_GROWTH_STAGES) {
            invalid("Growth stages must be between " + AgriPlant.MIN_GROWTH_STAGES + " and " + AgriPlant.MAX_GROWTH_STAGES);
        } else {
            patch.growthStages = stages;
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets whether bonemeal and fertilizers can accelerate this plant.")
    public PlantBuilder bonemeal(boolean value) { if (open()) patch.bonemeal = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the plant tier.")
    public PlantBuilder tier(int value) { if (open()) patch.tier = value; return this; }

    @ZenMethod
    @ZenDoc("Sets whether weeds can overtake this plant.")
    public PlantBuilder weedable(boolean value) { if (open()) patch.weedable = value; return this; }

    @ZenMethod
    @ZenDoc("Sets whether this plant behaves aggressively when spreading.")
    public PlantBuilder aggressive(boolean value) { if (open()) patch.aggressive = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the probability of spreading onto adjacent cross-crops (0.0 to 1.0).")
    public PlantBuilder spreadChance(double value) { if (validChance(value)) patch.spreadChance = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the probability of spontaneously spawning on cross-crops (0.0 to 1.0).")
    public PlantBuilder spawnChance(double value) { if (validChance(value)) patch.spawnChance = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the probability of this seed dropping from breaking grass (0.0 to 1.0).")
    public PlantBuilder grassDropChance(double value) { if (validChance(value)) patch.grassDropChance = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the base probability of dropping a seed when broken or harvested (0.0 to 1.0).")
    public PlantBuilder seedDropChance(double value) { if (validChance(value)) patch.seedDropChance = value; return this; }

    @ZenMethod
    @ZenDoc("Sets the extra seed drop probability per stat level (0.0 to 1.0).")
    public PlantBuilder seedDropBonus(double value) { if (validChance(value)) patch.seedDropBonus = value; return this; }

    @ZenMethod
    @ZenDoc("Enables or disables this plant.")
    public PlantBuilder enabled(boolean value) { if (open()) patch.enabled = value; return this; }

    @ZenMethod
    @ZenDoc("Sets whether per-crop custom data, modifiers, and tooltips are kept when moved with a trowel.")
    public PlantBuilder keepDataOnTrowel(boolean value) { if (open()) patch.keepDataOnTrowel = value; return this; }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired before this plant is planted on crop sticks.")
    public PlantBuilder onPlant(CropPlantHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.PLANT, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired when a player right-clicks this crop.")
    public PlantBuilder onInteract(CropInteractHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.INTERACT, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired before fertilizer is applied to this crop.")
    public PlantBuilder onFertilize(CropFertilizeHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.FERTILIZE, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired before this crop attempts to grow.")
    public PlantBuilder onGrowthCheck(CropGrowthCheckHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.GROWTH_CHECK, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired after this crop advances in growth stage.")
    public PlantBuilder onGrown(CropGrownHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.GROWN, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired before this crop is harvested.")
    public PlantBuilder onHarvestPrepare(CropHarvestPrepareHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.HARVEST_PREPARE, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired after this crop has been harvested.")
    public PlantBuilder onHarvested(CropHarvestedHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.HARVESTED, handler);
    }

    @ZenMethod
    @ZenDoc("Registers a plant-scoped callback fired when this plant is removed from crop sticks.")
    public PlantBuilder onRemove(CropRemoveHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.REMOVE, handler);
    }

    private PlantBuilder addEventListener(CropEventRegistry.EventKind kind, Object handler) {
        if (!open()) return this;
        if (handler == null) {
            invalid("Event handler must not be null for " + kind);
            return this;
        }
        String origin = CraftTweakerAPI.getScriptFileAndLine();
        patch.eventListeners.add(new CropEventRegistry.ListenerEntry(kind, handler, origin, patch.id));
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets the crop render type (\"hash\" or \"cross\").")
    public PlantBuilder renderType(String value) {
        if (text(value)) {
            try {
                patch.renderType = AgriRenderType.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                invalid("Unknown render type: " + value);
            }
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets the seed texture and 1 to 64 plant growth textures (resource ids without \".png\").")
    public PlantBuilder texture(String seedTexture, String... plantTextures) {
        seedTexture(seedTexture);
        return plantTextures(plantTextures);
    }

    @ZenMethod
    @ZenDoc("Sets the seed texture resource id without \".png\" (e.g. \"agricraft:items/seed_wheat\").")
    public PlantBuilder seedTexture(String value) {
        if (open() && validTexture(value)) patch.seedTexture = value;
        return this;
    }

    @ZenMethod
    @ZenDoc("Sets 1 to 64 plant growth stage texture resource ids without \".png\".")
    public PlantBuilder plantTextures(String... textures) {
        if (!open()) return this;
        if (textures == null || textures.length < 1 || textures.length > AgriTexture.MAX_PLANT_TEXTURES) {
            invalid("Expected 1 to " + AgriTexture.MAX_PLANT_TEXTURES + " plant textures");
            return this;
        }
        for (String texture : textures) if (!validTexture(texture)) return this;
        patch.plantTextures = Arrays.copyOf(textures, textures.length);
        return this;
    }

    @ZenMethod
    @ZenDoc("Finalizes and submits this plant definition or patch.")
    public void register() {
        if (!open()) return;
        closed = true;
        for (Runnable conversion : conversions) {
            try {
                conversion.run();
            } catch (RuntimeException e) {
                invalid(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        }
        patch.origin = CraftTweakerAPI.getScriptFileAndLine();
        if (valid) registry.submit(patch);
        else PlantScriptRegistry.log("Skipping invalid plant definition: " + patch.id);
    }

    boolean open() {
        if (closed) {
            PlantScriptRegistry.log("Plant builder already registered: " + patch.id);
            return false;
        }
        return true;
    }

    void invalid(String message) {
        valid = false;
        PlantScriptRegistry.log(patch.id + ": " + message);
    }

    private boolean text(String value) {
        if (!open()) return false;
        if (value == null) {
            invalid("Text value must not be null");
            return false;
        }
        return true;
    }

    boolean validChance(double value) {
        if (!open()) return false;
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            invalid("Probability must be between 0 and 1");
            return false;
        }
        return true;
    }

    boolean validProductId(String value) {
        if (!open()) return false;
        if (!AgriProduct.isValidId(value)) {
            invalid("Product id must match [a-z0-9_.-]+: " + value);
            return false;
        }
        return true;
    }

    private boolean validTexture(String value) {
        try {
            if (value == null || !value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                    || value.endsWith(".png") || value.contains("..")
                    || !new ResourceLocation(value).toString().equals(value)) {
                invalid("Expected a texture resource id without .png: " + value);
                return false;
            }
            return true;
        } catch (RuntimeException e) {
            invalid("Invalid texture resource id: " + value);
            return false;
        }
    }
}
