package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.agricraft.agricore.plant.AgriPlant;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.runtime.providers.ScriptProviderCustom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PlantScriptZenTest {

    @Test
    void registeredZenClassesCanCompileAndExecutePlantBuilders() {
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
        CraftTweakerLifecycle.register();
        CraftTweakerAPI.registerClass(Plants.class);
        CraftTweakerAPI.registerClass(PlantBuilder.class);
        CraftTweakerAPI.registerClass(PlantStack.class);
        CraftTweakerAPI.registerClass(PlantProduct.class);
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
                        + "Plants.modify(\"example:zen_plant\").growthChance(0.6).register();\n");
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
    }
}
