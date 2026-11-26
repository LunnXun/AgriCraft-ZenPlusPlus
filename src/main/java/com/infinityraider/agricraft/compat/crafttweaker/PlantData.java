package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.lang.AgriString;
import com.agricraft.agricore.plant.AgriCondition;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriRequirement;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriStack;
import com.agricraft.agricore.plant.AgriTexture;
import java.util.ArrayList;
import java.util.List;

final class PlantData {
    String id;
    String plantName;
    String seedName;
    List<AgriStack> seedItems;
    AgriString description;
    double growthChance;
    double growthBonus;
    Integer growthStages;
    boolean bonemeal;
    int tier;
    boolean weedable;
    boolean aggressive;
    double spreadChance;
    double spawnChance;
    double grassDropChance;
    double seedDropChance;
    double seedDropBonus;
    AgriProductList products;
    AgriRequirement requirement;
    AgriTexture texture;
    String path;
    boolean enabled;

    static PlantData defaults(String id) {
        PlantData data = from(new AgriPlant());
        data.id = id;
        data.plantName = id;
        data.seedName = id + " Seeds";
        data.description = new AgriString("");
        data.enabled = true;
        data.path = scriptPath(id);
        return data;
    }

    static AgriStack copyStack(AgriStack stack) {
        return new AgriStack(stack.getItem(), stack.getMeta(), stack.isIgnoreMeta(),
                stack.isUseOreDict(), stack.getTags(), new ArrayList<>(stack.getIgnoreTags()));
    }

    static String scriptPath(String id) {
        String path = id.replace(':', '/');
        return "crafttweaker/" + (path.endsWith("_plant") ? path : path + "_plant") + ".json";
    }

    static AgriProduct copyProduct(AgriProduct product) {
        return new AgriProduct(copyStack(product), product.getMin(), product.getMax(),
                product.getChance(), product.isRequired(), product.getId());
    }

    static AgriCondition copyCondition(AgriCondition condition) {
        return new AgriCondition(condition.getAmount(), condition.getMinX(), condition.getMinY(),
                condition.getMinZ(), condition.getMaxX(), condition.getMaxY(), condition.getMaxZ(),
                condition.getItem(), condition.getMeta(), condition.isIgnoreMeta(), condition.isUseOreDict(),
                condition.getTags(), new ArrayList<>(condition.getIgnoreTags()));
    }

    static PlantData from(AgriPlant source) {
        PlantData data = new PlantData();
        data.id = source.getId();
        data.plantName = source.getDefaultPlantName();
        data.seedName = source.getDefaultSeedName();
        data.seedItems = new ArrayList<>();
        source.getSeedItems().forEach(stack -> data.seedItems.add(copyStack(stack)));
        data.description = new AgriString(source.getDescription());
        data.growthChance = source.getGrowthChance();
        data.growthBonus = source.getGrowthBonus();
        data.growthStages = source.getRawGrowthStages();
        data.bonemeal = source.canBonemeal();
        data.tier = source.getTier();
        data.weedable = source.isWeedable();
        data.aggressive = source.isAgressive();
        data.spreadChance = source.getSpreadChance();
        data.spawnChance = source.getSpawnChance();
        data.grassDropChance = source.getGrassDropChance();
        data.seedDropChance = source.getSeedDropChance();
        data.seedDropBonus = source.getSeedDropBonus();
        List<AgriProduct> products = new ArrayList<>();
        source.getProducts().getAll().forEach(product -> products.add(copyProduct(product)));
        data.products = new AgriProductList(products);
        List<AgriCondition> conditions = new ArrayList<>();
        source.getRequirement().getConditions().forEach(condition -> conditions.add(copyCondition(condition)));
        data.requirement = new AgriRequirement(
                source.getRequirement().getSoilIds(),
                conditions,
                source.getRequirement().getMinLight(),
                source.getRequirement().getMaxLight()
        );
        data.texture = new AgriTexture(
                source.getTexture().getRenderType(),
                source.getTexture().getSeedTexture(),
                source.getTexture().getPlantTextures()
        );
        data.path = source.getPath();
        data.enabled = source.isEnabled();
        return data;
    }

    PlantData copy() {
        PlantData copy = new PlantData();
        copy.id = id;
        copy.plantName = plantName;
        copy.seedName = seedName;
        copy.seedItems = new ArrayList<>();
        seedItems.forEach(stack -> copy.seedItems.add(copyStack(stack)));
        copy.description = new AgriString(description);
        copy.growthChance = growthChance;
        copy.growthBonus = growthBonus;
        copy.growthStages = growthStages;
        copy.bonemeal = bonemeal;
        copy.tier = tier;
        copy.weedable = weedable;
        copy.aggressive = aggressive;
        copy.spreadChance = spreadChance;
        copy.spawnChance = spawnChance;
        copy.grassDropChance = grassDropChance;
        copy.seedDropChance = seedDropChance;
        copy.seedDropBonus = seedDropBonus;
        List<AgriProduct> copiedProducts = new ArrayList<>();
        products.getAll().forEach(product -> copiedProducts.add(copyProduct(product)));
        copy.products = new AgriProductList(copiedProducts);
        copy.requirement = new AgriRequirement(
                requirement.getSoilIds(), copyConditions(requirement.getConditions()),
                requirement.getMinLight(), requirement.getMaxLight()
        );
        copy.texture = new AgriTexture(
                texture.getRenderType(), texture.getSeedTexture(), texture.getPlantTextures()
        );
        copy.path = path;
        copy.enabled = enabled;
        return copy;
    }

    private static List<AgriCondition> copyConditions(List<AgriCondition> conditions) {
        List<AgriCondition> copy = new ArrayList<>();
        conditions.forEach(condition -> copy.add(copyCondition(condition)));
        return copy;
    }

    AgriPlant toPlant() {
        return new AgriPlant(
                id, plantName, seedName, new ArrayList<>(seedItems), new AgriString(description),
                bonemeal, tier, growthChance, growthBonus, growthStages, weedable, aggressive,
                spreadChance, spawnChance, grassDropChance, seedDropChance, seedDropBonus,
                new AgriProductList(copyProducts(products.getAll())),
                new AgriRequirement(requirement.getSoilIds(), copyConditions(requirement.getConditions()),
                        requirement.getMinLight(), requirement.getMaxLight()),
                new AgriTexture(texture.getRenderType(), texture.getSeedTexture(), texture.getPlantTextures()),
                path, enabled
        );
    }

    private static List<AgriProduct> copyProducts(List<AgriProduct> products) {
        List<AgriProduct> copy = new ArrayList<>();
        products.forEach(product -> copy.add(copyProduct(product)));
        return copy;
    }
}
