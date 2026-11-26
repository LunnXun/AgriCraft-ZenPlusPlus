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

    @ZenMethod public PlantBuilder name(String value) { if (text(value)) patch.plantName = value; return this; }
    @ZenMethod public PlantBuilder seedName(String value) { if (text(value)) patch.seedName = value; return this; }
    @ZenMethod public PlantBuilder description(String value) { if (text(value)) patch.description = value; return this; }

    @ZenMethod
    public PlantBuilder descriptionTranslation(String locale, String value) {
        if (text(locale) && text(value)) patch.translations.put(locale, value);
        return this;
    }

    @ZenMethod
    public PlantBuilder clearDescriptionTranslations() {
        if (open()) {
            patch.clearTranslations = true;
            patch.translations.clear();
        }
        return this;
    }

    @ZenMethod public PlantBuilder seed(IIngredient ingredient) { return addSeed(ingredient); }
    @ZenMethod public PlantBuilder seed(PlantStack stack) { return addSeed(stack); }
    @ZenMethod public PlantBuilder addSeed(IIngredient ingredient) { return addSeed(new PlantStack(ingredient)); }

    @ZenMethod
    public PlantBuilder addSeed(PlantStack stack) {
        if (open()) conversions.add(() -> {
            AgriStack value = stack.resolve();
            patch.seedOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    public PlantBuilder setSeeds(IIngredient... ingredients) {
        clearSeeds();
        if (ingredients == null) invalid("Seed array must not be null");
        else for (IIngredient ingredient : ingredients) addSeed(ingredient);
        return this;
    }

    @ZenMethod
    public PlantBuilder setSeedStacks(PlantStack... stacks) {
        clearSeeds();
        if (stacks == null) invalid("Seed array must not be null");
        else for (PlantStack stack : stacks) addSeed(stack);
        return this;
    }

    @ZenMethod
    public PlantBuilder clearSeeds() {
        if (open()) conversions.add(() -> patch.seedOperations.add(List::clear));
        return this;
    }

    @ZenMethod
    public PlantBuilder product(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return addProduct(new PlantProduct(new PlantStack(ingredient), min, max, chance, required));
    }

    @ZenMethod public PlantBuilder product(PlantProduct product) { return addProduct(product); }

    @ZenMethod
    public PlantBuilder addProduct(IIngredient ingredient, int min, int max, double chance, boolean required) {
        return product(ingredient, min, max, chance, required);
    }

    @ZenMethod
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
    public PlantProductModifier productById(String id) {
        PlantProductModifier modifier = new PlantProductModifier(this);
        if (!open()) return modifier;
        if (!validProductId(id)) return modifier;
        conversions.add(() -> patch.productOperations.add(products -> modifier.applyById(products, id)));
        return modifier;
    }

    @ZenMethod
    public PlantProductModifier modifyProduct(IIngredient ingredient) {
        return modifyProduct(new PlantStack(ingredient));
    }

    @ZenMethod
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
    public PlantBuilder setProductChance(int index, double chance) {
        return productAt(index).setChance(chance).build();
    }

    @ZenMethod
    public PlantBuilder setProductChance(String id, double chance) {
        return productById(id).setChance(chance).build();
    }

    @ZenMethod
    public PlantBuilder setProductChance(IIngredient ingredient, double chance) {
        return modifyProduct(ingredient).setChance(chance).build();
    }

    @ZenMethod
    public PlantBuilder setProductChance(PlantStack stack, double chance) {
        return modifyProduct(stack).setChance(chance).build();
    }

    @ZenMethod
    public PlantBuilder setProducts(PlantProduct... products) {
        clearProducts();
        if (products == null) invalid("Product array must not be null");
        else for (PlantProduct product : products) addProduct(product);
        return this;
    }

    @ZenMethod
    public PlantBuilder clearProducts() {
        if (open()) conversions.add(() -> patch.productOperations.add(List::clear));
        return this;
    }

    @ZenMethod public PlantBuilder soil(String id) { return addSoil(id); }

    @ZenMethod
    public PlantBuilder addSoil(String id) {
        if (text(id) && !id.trim().isEmpty()) {
            patch.soilOperations.add(values -> values.add(id));
            patch.explicitSoils.add(id);
        }
        else if (id != null && id.trim().isEmpty()) invalid("Soil id must not be empty");
        return this;
    }

    @ZenMethod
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
    public PlantBuilder clearSoils() {
        if (open()) {
            patch.soilOperations.add(List::clear);
            patch.explicitSoils.clear();
        }
        return this;
    }

    @ZenMethod
    public PlantBuilder condition(IIngredient ingredient, int amount,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return addCondition(Plants.condition(ingredient, amount, minX, minY, minZ, maxX, maxY, maxZ));
    }

    @ZenMethod public PlantBuilder condition(PlantCondition condition) { return addCondition(condition); }

    @ZenMethod
    public PlantBuilder addCondition(IIngredient ingredient, int amount,
                                    int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return condition(ingredient, amount, minX, minY, minZ, maxX, maxY, maxZ);
    }

    @ZenMethod
    public PlantBuilder addCondition(PlantCondition condition) {
        if (open()) conversions.add(() -> {
            AgriCondition value = condition.resolve();
            patch.conditionOperations.add(values -> values.add(value));
        });
        return this;
    }

    @ZenMethod
    public PlantBuilder setConditions(PlantCondition... conditions) {
        clearConditions();
        if (conditions == null) invalid("Condition array must not be null");
        else for (PlantCondition condition : conditions) addCondition(condition);
        return this;
    }

    @ZenMethod
    public PlantBuilder clearConditions() {
        if (open()) conversions.add(() -> patch.conditionOperations.add(List::clear));
        return this;
    }

    @ZenMethod public PlantBuilder minLight(int value) { if (open()) patch.minLight = value; return this; }
    @ZenMethod public PlantBuilder maxLight(int value) { if (open()) patch.maxLight = value; return this; }
    @ZenMethod public PlantBuilder growthChance(double value) { if (validChance(value)) patch.growthChance = value; return this; }
    @ZenMethod public PlantBuilder growthBonus(double value) { if (validChance(value)) patch.growthBonus = value; return this; }

    @ZenMethod
    public PlantBuilder growthStages(int stages) {
        if (!open()) return this;
        if (stages < AgriPlant.MIN_GROWTH_STAGES || stages > AgriPlant.MAX_GROWTH_STAGES) {
            invalid("Growth stages must be between " + AgriPlant.MIN_GROWTH_STAGES + " and " + AgriPlant.MAX_GROWTH_STAGES);
        } else {
            patch.growthStages = stages;
        }
        return this;
    }
    @ZenMethod public PlantBuilder bonemeal(boolean value) { if (open()) patch.bonemeal = value; return this; }
    @ZenMethod public PlantBuilder tier(int value) { if (open()) patch.tier = value; return this; }
    @ZenMethod public PlantBuilder weedable(boolean value) { if (open()) patch.weedable = value; return this; }
    @ZenMethod public PlantBuilder aggressive(boolean value) { if (open()) patch.aggressive = value; return this; }
    @ZenMethod public PlantBuilder spreadChance(double value) { if (validChance(value)) patch.spreadChance = value; return this; }
    @ZenMethod public PlantBuilder spawnChance(double value) { if (validChance(value)) patch.spawnChance = value; return this; }
    @ZenMethod public PlantBuilder grassDropChance(double value) { if (validChance(value)) patch.grassDropChance = value; return this; }
    @ZenMethod public PlantBuilder seedDropChance(double value) { if (validChance(value)) patch.seedDropChance = value; return this; }
    @ZenMethod public PlantBuilder seedDropBonus(double value) { if (validChance(value)) patch.seedDropBonus = value; return this; }
    @ZenMethod public PlantBuilder enabled(boolean value) { if (open()) patch.enabled = value; return this; }
    @ZenMethod public PlantBuilder keepDataOnTrowel(boolean value) { if (open()) patch.keepDataOnTrowel = value; return this; }

    @ZenMethod
    public PlantBuilder onPlant(CropPlantHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.PLANT, handler);
    }

    @ZenMethod
    public PlantBuilder onInteract(CropInteractHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.INTERACT, handler);
    }

    @ZenMethod
    public PlantBuilder onFertilize(CropFertilizeHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.FERTILIZE, handler);
    }

    @ZenMethod
    public PlantBuilder onGrowthCheck(CropGrowthCheckHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.GROWTH_CHECK, handler);
    }

    @ZenMethod
    public PlantBuilder onGrown(CropGrownHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.GROWN, handler);
    }

    @ZenMethod
    public PlantBuilder onHarvestPrepare(CropHarvestPrepareHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.HARVEST_PREPARE, handler);
    }

    @ZenMethod
    public PlantBuilder onHarvested(CropHarvestedHandler handler) {
        return addEventListener(CropEventRegistry.EventKind.HARVESTED, handler);
    }

    @ZenMethod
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
    public PlantBuilder texture(String seedTexture, String... plantTextures) {
        seedTexture(seedTexture);
        return plantTextures(plantTextures);
    }

    @ZenMethod
    public PlantBuilder seedTexture(String value) {
        if (open() && validTexture(value)) patch.seedTexture = value;
        return this;
    }

    @ZenMethod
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
