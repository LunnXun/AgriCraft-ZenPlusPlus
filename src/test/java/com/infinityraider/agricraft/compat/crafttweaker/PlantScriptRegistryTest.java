package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.*;
import com.agricraft.agricore.lang.AgriString;
import com.agricraft.agricore.plant.*;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.oredict.IOreDictEntry;
import crafttweaker.runtime.ScriptLoader;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlantScriptRegistryTest {
    private PlantScriptRegistry registry;
    private ScriptLoader loader;

    @BeforeEach
    void setUp() {
        resetCore();
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                Collections.singletonList(new AgriStack("minecraft:farmland"))));
        registry = new PlantScriptRegistry();
        loader = loader("crafttweaker");
        registry.begin(loader, false);
    }

    @AfterEach
    void tearDown() {
        resetCore();
    }

    private static void resetCore() {
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
    }

    private static ScriptLoader loader(String name) {
        ScriptLoader loader = new ScriptLoader(name);
        loader.setMainName(name);
        return loader;
    }

    private PlantBuilder create(String id) { return new PlantBuilder(id, true, registry); }
    private PlantBuilder modify(String id) { return new PlantBuilder(id, false, registry); }

    private void apply() {
        registry.finish(loader, true);
        registry.apply(AgriCore.getPlants());
    }

    private AgriPlant baseline(String id) {
        PlantData data = PlantData.defaults(id);
        data.plantName = "Original plant";
        data.seedName = "Original seed";
        data.description = new AgriString("Original description", Collections.singletonMap("zh_cn", "Localized"));
        data.texture = new AgriTexture(AgriRenderType.CROSS, "example:seed", new String[]{"example:first", "example:last"});
        data.requirement = new AgriRequirement(Collections.singletonList("farmland_soil"), Collections.emptyList(), 3, 15);
        AgriPlant plant = data.toPlant();
        AgriCore.getPlants().addPlant(plant);
        return plant;
    }

    @Test
    void createSetsFieldsAndUsesVanillaGrowthDefaults() {
        create("example:iron_plant").name("Iron Plant").seedName("Iron Seeds").description("Iron.")
                .soil("farmland_soil").minLight(2).maxLight(14).bonemeal(false).tier(3)
                .weedable(true).aggressive(true).spawnChance(0.1).spreadChance(0.2)
                .grassDropChance(0.3).seedDropChance(0.4).seedDropBonus(0.05)
                .texture("example:seed", "example:stage0", "example:stage1").register();
        apply();
        AgriPlant plant = AgriCore.getPlants().getPlant("example:iron_plant");
        assertNotNull(plant);
        assertEquals("Iron Plant", plant.getDefaultPlantName());
        assertEquals("Iron Seeds", plant.getDefaultSeedName());
        assertEquals("Iron.", plant.getDescription().getDefaultText());
        assertEquals(0.9, plant.getGrowthChance());
        assertEquals(0.025, plant.getGrowthBonus());
        assertEquals(2, plant.getGrowthStages());
        assertFalse(plant.canBonemeal());
        assertTrue(plant.isWeedable());
        assertTrue(plant.isAgressive());
        assertEquals(3, plant.getTier());
        assertEquals(0.4, plant.getSeedDropChance());
        assertEquals("crafttweaker/example/iron_plant.json", plant.getPath());
    }

    @Test
    void modifyPreservesNamesLocalizationTexturesAndRequirements() {
        AgriPlant original = baseline("original_plant");
        modify("original_plant").growthChance(0.4).register();
        apply();
        AgriPlant plant = AgriCore.getPlants().getPlant("original_plant");
        assertNotSame(original, plant);
        assertEquals(0.4, plant.getGrowthChance());
        assertEquals("Original plant", plant.getDefaultPlantName());
        assertEquals("Original seed", plant.getDefaultSeedName());
        assertEquals("Localized", plant.getDescription().getTranslations().get("zh_cn"));
        assertArrayEquals(original.getTexture().getPlantTextures(), plant.getTexture().getPlantTextures());
        assertEquals(3, plant.getRequirement().getMinLight());
        assertEquals(Collections.singletonList("farmland_soil"), plant.getRequirement().getSoilIds());
        assertEquals(0.9, original.getGrowthChance());
    }

    @Test
    void modifyCanRetainJsonPlantWithUnavailableOptionalSoils() {
        PlantData data = PlantData.from(baseline("original_plant"));
        data.requirement = new AgriRequirement(
                Arrays.asList("farmland_soil", "missing_optional_soil"), Collections.emptyList(), 3, 15);
        AgriCore.getPlants().replacePlant(data.toPlant());

        modify("original_plant").growthChance(0.4).register();
        apply();

        AgriPlant plant = AgriCore.getPlants().getPlant("original_plant");
        assertEquals(0.4, plant.getGrowthChance());
        assertEquals(Collections.singletonList("farmland_soil"), plant.getRequirement().getSoilIds());
    }

    @Test
    void createReplacesExistingJsonInsteadOfMergingIt() {
        baseline("original_plant");
        create("original_plant").name("Replacement").register();
        apply();
        AgriPlant plant = AgriCore.getPlants().getPlant("original_plant");
        assertEquals("Replacement", plant.getDefaultPlantName());
        assertEquals(8, plant.getGrowthStages());
        assertEquals(AgriRenderType.HASH, plant.getTexture().getRenderType());
        assertTrue(plant.getRequirement().getSoilIds().isEmpty());
    }

    @Test
    void sameLoaderAppliesOperationsInExecutionOrder() {
        create("ordered_plant").growthChance(0.2).name("First").register();
        modify("ordered_plant").growthChance(0.4).register();
        modify("ordered_plant").name("Last").register();
        apply();
        AgriPlant plant = AgriCore.getPlants().getPlant("ordered_plant");
        assertEquals("Last", plant.getDefaultPlantName());
        assertEquals(0.4, plant.getGrowthChance());
    }

    @Test
    void nestedLoadersAreOrderedByCompletion() {
        create("ordered_plant").name("Parent").register();
        ScriptLoader nested = loader("nested");
        registry.begin(nested, false);
        create("ordered_plant").name("Nested").register();
        registry.finish(nested, true);
        apply();
        assertEquals("Parent", AgriCore.getPlants().getPlant("ordered_plant").getDefaultPlantName());
    }

    @Test
    void abortedLoaderDiscardsAllItsOperationsAndPreservesJson() {
        AgriPlant original = baseline("original_plant");
        modify("original_plant").name("Bad change").register();
        create("new_plant").register();
        registry.abort(loader);
        registry.apply(AgriCore.getPlants());
        assertSame(original, AgriCore.getPlants().getPlant("original_plant"));
        assertFalse(AgriCore.getPlants().hasPlant("new_plant"));
    }

    @Test
    void runtimeErrorDiscardsOperationsEvenWhenLoaderReportsSuccess() {
        create("new_plant").register();
        registry.error();
        apply();
        assertFalse(AgriCore.getPlants().hasPlant("new_plant"));
    }

    @Test
    void syntaxCommandDoesNotAddDefinitionsOrPoisonOuterLoader() {
        create("real_plant").register();
        ScriptLoader syntax = loader("syntax");
        registry.begin(syntax, true);
        create("syntax_plant").register();
        registry.error();
        registry.finish(syntax, true);
        apply();
        assertTrue(AgriCore.getPlants().hasPlant("real_plant"));
        assertFalse(AgriCore.getPlants().hasPlant("syntax_plant"));
    }

    @Test
    void invalidModifyPreservesPreviousSuccessfulDefinition() {
        create("plant").name("Good").growthChance(0.3).register();
        modify("plant").soil("missing_soil").name("Invalid").register();
        create("other_plant").register();
        apply();
        assertEquals("Good", AgriCore.getPlants().getPlant("plant").getDefaultPlantName());
        assertTrue(AgriCore.getPlants().getPlant("plant").getRequirement().getSoilIds().isEmpty());
        assertTrue(AgriCore.getPlants().hasPlant("other_plant"));
    }

    @Test
    void invalidBuilderAndMissingModifyDoNotPreventOtherRegistrations() {
        create("bad_plant").growthChance(Double.NaN).register();
        modify("missing_plant").register();
        create("valid_plant").register();
        apply();
        assertFalse(AgriCore.getPlants().hasPlant("bad_plant"));
        assertFalse(AgriCore.getPlants().hasPlant("missing_plant"));
        assertTrue(AgriCore.getPlants().hasPlant("valid_plant"));
    }

    @Test
    void failedReplacementPreservesOriginalJsonObject() {
        AgriPlant original = baseline("plant");
        create("plant").minLight(15).maxLight(1).register();
        apply();
        assertSame(original, AgriCore.getPlants().getPlant("plant"));
    }

    @Test
    void disablingPlantOverridesJsonAndCanBeEnabledByLaterOperation() {
        baseline("plant");
        modify("plant").enabled(false).register();
        modify("plant").enabled(true).register();
        baseline("disabled_plant");
        modify("disabled_plant").enabled(false).register();
        apply();
        AgriCore.getPlants().validate();
        assertTrue(AgriCore.getPlants().hasPlant("plant"));
        assertFalse(AgriCore.getPlants().hasPlant("disabled_plant"));
    }

    @Test
    void renderTypeDoesNotReplaceExistingTextures() {
        baseline("plant");
        modify("plant").renderType("hash").seedTexture("example:changed_seed").register();
        apply();
        AgriTexture texture = AgriCore.getPlants().getPlant("plant").getTexture();
        assertEquals(AgriRenderType.HASH, texture.getRenderType());
        assertEquals("example:changed_seed", texture.getSeedTexture());
        assertArrayEquals(new String[]{"example:first", "example:last"}, texture.getPlantTextures());
    }

    @Test
    void listsReplaceAppendAndClearInCallOrder() {
        IIngredient iron = ore("containIron");
        IIngredient gold = ore("containGold");
        create("plant").seed(iron).setSeeds(gold).addSeed(iron)
                .product(iron, 1, 1, 1, true)
                .setProducts(Plants.product(gold, 2, 3, 0.5, false))
                .addProduct(Plants.product(iron, 1, 2, 0.2, true))
                .condition(iron, 1, 0, -2, 0, 0, -2, 0)
                .setConditions(Plants.condition(gold, 1, 0, -1, 0, 0, -1, 0))
                .addCondition(Plants.condition(iron, 1, 0, -2, 0, 0, -2, 0))
                .setSoils("missing").clearSoils().addSoil("farmland_soil").register();
        apply();
        AgriPlant plant = AgriCore.getPlants().getPlant("plant");
        assertNotNull(plant);
        assertEquals(Arrays.asList("oredict:containGold", "oredict:containIron"),
                Arrays.asList(plant.getSeedItems().iterator().next().getItem(),
                        plant.getSeedItems().stream().skip(1).findFirst().get().getItem()));
        assertEquals(2, plant.getProducts().getAll().size());
        assertEquals("oredict:containGold", plant.getProducts().getAll().get(0).getItem());
        assertEquals(2, plant.getProducts().getAll().get(0).getMin());
        assertEquals(2, plant.getRequirement().getConditions().size());
        assertEquals(-1, plant.getRequirement().getConditions().get(0).getMinY());
        assertEquals(Collections.singletonList("farmland_soil"), plant.getRequirement().getSoilIds());
    }

    @Test
    void builderCannotBeReusedAndRegistrationFreezesAfterStartup() {
        PlantBuilder builder = create("plant").name("First");
        builder.register();
        builder.name("Second").register();
        apply();
        assertEquals("First", AgriCore.getPlants().getPlant("plant").getDefaultPlantName());
        ScriptLoader reload = loader("reload");
        registry.begin(reload, false);
        create("late_plant").register();
        registry.finish(reload, true);
        registry.apply(AgriCore.getPlants());
        assertFalse(AgriCore.getPlants().hasPlant("late_plant"));
    }

    private static IOreDictEntry ore(String name) {
        return (IOreDictEntry) Proxy.newProxyInstance(IOreDictEntry.class.getClassLoader(),
                new Class<?>[]{IOreDictEntry.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getName")) return name;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 1;
                    return null;
                });
    }
}
