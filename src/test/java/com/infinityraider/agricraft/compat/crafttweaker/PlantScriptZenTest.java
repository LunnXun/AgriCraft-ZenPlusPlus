package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.runtime.providers.ScriptProviderCustom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PlantScriptZenTest {

    @Test
    void registeredZenClassesCanCompileAndExecutePlantBuilders() {
        ScriptTransactionCoordinator.GLOBAL.resetForTests();
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
        PlantData existing = PlantData.defaults("example:existing_products");
        existing.products = new AgriProductList(new ArrayList<>(Arrays.asList(
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 2, 0.9, true),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 1, 1, 0.2, true),
                new AgriProduct(new AgriStack("minecraft:gold_ingot", 0, false, false, ""), 1, 1, 0.1, true)
        )));
        AgriCore.getPlants().addPlant(existing.toPlant());

        CraftTweakerLifecycle.register();
        CraftTweakerAPI.registerClass(Plants.class);
        CraftTweakerAPI.registerClass(PlantBuilder.class);
        CraftTweakerAPI.registerClass(PlantStack.class);
        CraftTweakerAPI.registerClass(PlantProduct.class);
        CraftTweakerAPI.registerClass(PlantProductModifier.class);
        CraftTweakerAPI.registerClass(PlantCondition.class);

        ScriptProviderCustom provider = new ScriptProviderCustom("crafttweaker");
        provider.add("plant_builder_test.zs",
                "import mods.agricraft.Plants;\n"
                        + "Plants.create(\"example:zen_plant\")\n"
                        + "    .name(\"Zen Plant\")\n"
                        + "    .seedName(\"Zen Seeds\")\n"
                        + "    .description(\"Created from ZenScript\")\n"
                        + "    .growthChance(0.4)\n"
                        + "    .growthBonus(0.1)\n"
                        + "    .texture(\"example:items/seed\", \"example:blocks/plant/0\", \"example:blocks/plant/1\")\n"
                        + "    .register();\n"
                        + "Plants.modify(\"example:zen_plant\").growthChance(0.6).register();\n"
                        + "Plants.modify(\"example:existing_products\")\n"
                        + "    .productAt(0).id(\"main_wheat\").setChance(0.65).amount(2, 4).required(false).build()\n"
                        + "    .productById(\"main_wheat\").setChance(0.75).build()\n"
                        + "    .setProductChance(\"main_wheat\", 0.8)\n"
                        + "    .productAt(1).remove().build()\n"
                        + "    .setProductChance(1, 0.0)\n"
                        + "    .register();\n");
        CraftTweakerAPI.tweaker.setScriptProvider(provider);
        CraftTweakerAPI.tweaker.loadScript(false, "crafttweaker");

        PlantScriptRegistry.applyToRawPlants();
        AgriPlant plant = AgriCore.getPlants().getPlant("example:zen_plant");
        assertNotNull(plant);
        assertEquals("Zen Plant", plant.getDefaultPlantName());
        assertEquals("Zen Seeds", plant.getDefaultSeedName());
        assertEquals("Created from ZenScript", plant.getDescription().getDefaultText());
        assertEquals(0.6, plant.getGrowthChance());
        assertEquals(0.1, plant.getGrowthBonus());
        assertEquals(2, plant.getGrowthStages());

        AgriPlant modified = AgriCore.getPlants().getPlant("example:existing_products");
        assertNotNull(modified);
        List<AgriProduct> products = modified.getProducts().getAll();
        assertEquals(2, products.size());
        assertEquals("main_wheat", products.get(0).getId());
        assertEquals(0.8, products.get(0).getChance());
        assertEquals(2, products.get(0).getMin());
        assertEquals(4, products.get(0).getMax());
        assertFalse(products.get(0).isRequired());
        assertEquals("minecraft:gold_ingot", products.get(1).getItem());
        assertEquals(0.0, products.get(1).getChance());
    }
}
