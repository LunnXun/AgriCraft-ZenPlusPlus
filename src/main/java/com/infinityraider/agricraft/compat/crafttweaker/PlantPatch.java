package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriCondition;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriRenderType;
import com.agricraft.agricore.plant.AgriStack;
import com.agricraft.agricore.plant.AgriTexture;
import com.agricraft.agricore.lang.AgriString;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class PlantPatch {
    final String id;
    final boolean create;
    final List<Consumer<List<AgriStack>>> seedOperations = new ArrayList<>();
    final List<Consumer<List<AgriProduct>>> productOperations = new ArrayList<>();
    final List<Consumer<List<String>>> soilOperations = new ArrayList<>();
    final Set<String> explicitSoils = new LinkedHashSet<>();
    final List<Consumer<List<AgriCondition>>> conditionOperations = new ArrayList<>();
    final Map<String, String> translations = new LinkedHashMap<>();
    final List<CropEventRegistry.ListenerEntry> eventListeners = new ArrayList<>();
    boolean clearTranslations;
    Boolean keepDataOnTrowel;
    String origin;

    String plantName;
    String seedName;
    String description;
    Double growthChance;
    Double growthBonus;
    Integer growthStages;
    Boolean bonemeal;
    Integer tier;
    Boolean weedable;
    Boolean aggressive;
    Double spreadChance;
    Double spawnChance;
    Double grassDropChance;
    Double seedDropChance;
    Double seedDropBonus;
    Integer minLight;
    Integer maxLight;
    Boolean enabled;
    AgriRenderType renderType;
    String seedTexture;
    String[] plantTextures;

    PlantPatch(String id, boolean create) {
        this.id = id;
        this.create = create;
    }

    PlantData apply(PlantData source) {
        PlantData data = source.copy();
        data.id = id;
        data.path = PlantData.scriptPath(id);
        if (plantName != null) data.plantName = plantName;
        if (seedName != null) data.seedName = seedName;
        Map<String, String> localized = clearTranslations ? new LinkedHashMap<>() : data.description.getTranslations();
        localized.putAll(translations);
        data.description = new AgriString(description == null ? data.description.getDefaultText() : description, localized);
        if (growthChance != null) data.growthChance = growthChance;
        if (growthBonus != null) data.growthBonus = growthBonus;
        if (growthStages != null) data.growthStages = growthStages;
        if (bonemeal != null) data.bonemeal = bonemeal;
        if (tier != null) data.tier = tier;
        if (weedable != null) data.weedable = weedable;
        if (aggressive != null) data.aggressive = aggressive;
        if (spreadChance != null) data.spreadChance = spreadChance;
        if (spawnChance != null) data.spawnChance = spawnChance;
        if (grassDropChance != null) data.grassDropChance = grassDropChance;
        if (seedDropChance != null) data.seedDropChance = seedDropChance;
        if (seedDropBonus != null) data.seedDropBonus = seedDropBonus;
        if (minLight != null) data.requirement = new com.agricraft.agricore.plant.AgriRequirement(
                data.requirement.getSoilIds(), data.requirement.getConditions(), minLight, data.requirement.getMaxLight());
        if (maxLight != null) data.requirement = new com.agricraft.agricore.plant.AgriRequirement(
                data.requirement.getSoilIds(), data.requirement.getConditions(), data.requirement.getMinLight(), maxLight);
        if (enabled != null) data.enabled = enabled;
        data.texture = new AgriTexture(renderType == null ? data.texture.getRenderType() : renderType,
                seedTexture == null ? data.texture.getSeedTexture() : seedTexture,
                plantTextures == null ? data.texture.getPlantTextures() : plantTextures);

        List<AgriStack> seeds = new ArrayList<>(data.seedItems);
        seedOperations.forEach(operation -> operation.accept(seeds));
        data.seedItems = seeds;

        List<AgriProduct> products = new ArrayList<>(data.products.getAll());
        productOperations.forEach(operation -> operation.accept(products));
        data.products = new com.agricraft.agricore.plant.AgriProductList(products);

        List<String> soils = data.requirement.getSoilIds();
        soilOperations.forEach(operation -> operation.accept(soils));
        List<AgriCondition> conditions = data.requirement.getConditions();
        conditionOperations.forEach(operation -> operation.accept(conditions));
        data.requirement = new com.agricraft.agricore.plant.AgriRequirement(
                soils, conditions, data.requirement.getMinLight(), data.requirement.getMaxLight());
        return data;
    }
}
