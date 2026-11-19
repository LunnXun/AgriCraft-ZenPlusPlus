package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.plant.AgriMutation;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriSoil;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.compat.vanilla.SeedWrapper;
import com.infinityraider.agricraft.compat.vanilla.BonemealWrapper;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.core.JsonSoil;
import com.infinityraider.agricraft.core.ModConverter;
import com.infinityraider.agricraft.core.ModValidator;
import com.infinityraider.agricraft.impl.v1.AgriSoilRegistry;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import crafttweaker.runtime.ScriptLoader;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockFarmland;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScriptDomainTest {
    private ScriptTransactionCoordinator coordinator;
    private SoilScriptRegistry soils;
    private PlantScriptRegistry plants;
    private MutationScriptRegistry mutations;
    private FertilizerScriptRegistry fertilizers;
    private ScriptLoader loader;

    @BeforeEach
    void setUp() {
        Bootstrap.register();
        resetCore();
        coordinator = new ScriptTransactionCoordinator();
        soils = new SoilScriptRegistry(coordinator);
        plants = new PlantScriptRegistry(coordinator);
        mutations = new MutationScriptRegistry(coordinator);
        fertilizers = new FertilizerScriptRegistry(coordinator);
        loader = loader("domains");
        coordinator.begin(loader, false);
        AgriCore.getSoils().addSoil(new AgriSoil("dirt_soil", "Dirt",
                new ArrayList<>(Collections.singletonList(new com.agricraft.agricore.plant.AgriStack("minecraft:dirt")))));
        for (String id : new String[]{"zen_test:parent_a", "zen_test:parent_b", "zen_test:child"}) {
            AgriCore.getPlants().addPlant(PlantData.defaults(id).toPlant());
        }
    }

    @AfterEach
    void tearDown() {
        FertilizerScriptRegistry.unregisterScripted("zen_test:mutation_fertilizer");
        FertilizerScriptRegistry.unregisterScripted("zen_test:ore_fertilizer");
        AgriApi.getFertilizerRegistry().unregisterAdapter(BonemealWrapper.INSTANCE);
        resetCore();
    }

    @Test
    void soilsAndMutationsCreateAndModifyByStableId() {
        new SoilBuilder("zen_test:rich_soil", true, soils)
                .name("Rich Soil").variant(item(new ItemStack(Blocks.DIRT)))
                .variant(item(new ItemStack(Blocks.FARMLAND))).register();
        new SoilBuilder("zen_test:rich_soil", false, soils).name("Very Rich Soil").register();
        new MutationBuilder("zen_test:flower_mutation", true, mutations)
                .child("zen_test:child").parents("zen_test:parent_a", "zen_test:parent_b")
                .chance(0.4).register();
        new MutationBuilder("zen_test:flower_mutation", false, mutations).chance(0.8).register();
        coordinator.finish(loader, true);

        soils.apply(AgriCore.getSoils(), false);
        mutations.apply(AgriCore.getMutations(), true);

        AgriSoil soil = AgriCore.getSoils().getSoil("zen_test:rich_soil");
        assertEquals("Very Rich Soil", soil.getDefaultName());
        assertEquals(2, soil.getVarientStacks().size());
        AgriMutation mutation = AgriCore.getMutations().getMutationById("zen_test:flower_mutation");
        assertNotNull(mutation);
        assertEquals(0.8, mutation.getChance());
        assertEquals("zen_test:child", mutation.getChildId());

        AgriMutation synchronizedMutation = new com.google.gson.Gson().fromJson(
                new com.google.gson.Gson().toJson(mutation), AgriMutation.class);
        assertEquals(mutation.getId(), synchronizedMutation.getId());
    }

    @Test
    void scriptedFarmlandDoesNotInheritDirtOrMatchSandOrPodzol() {
        String id = "zen_test:farmland_only";
        new SoilBuilder(id, true, soils).name("Farmland")
                .variant(new PlantStack(item(new ItemStack(Blocks.FARMLAND))).ignoreMeta(true))
                .register();
        new SoilBuilder("zen_test:empty_soil", true, soils).register();
        coordinator.finish(loader, true);
        soils.apply(AgriCore.getSoils(), true);

        AgriSoil soil = AgriCore.getSoils().getSoil(id);
        assertEquals(1, soil.getVarientStacks().size());
        assertFalse(AgriCore.getSoils().hasSoil("zen_test:empty_soil"));
        AgriSoilRegistry registry = new AgriSoilRegistry();
        registry.add(new JsonSoil(soil));
        assertEquals(id, registry.get(Blocks.FARMLAND.getDefaultState()).get().getId());
        assertTrue(registry.contains(Blocks.FARMLAND.getDefaultState().withProperty(BlockFarmland.MOISTURE, 7)));
        assertFalse(registry.contains(Blocks.DIRT.getDefaultState()));
        assertFalse(registry.contains(Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.PODZOL)));
        assertFalse(registry.contains(Blocks.SAND.getDefaultState()));
    }

    @Test
    void scriptedOreSoilMatchesMultipleMembersButNotOtherOres() {
        String oreName = "agricraftZenSoilAlternatives";
        OreDictionary.registerOre(oreName, new ItemStack(Blocks.DIRT));
        OreDictionary.registerOre(oreName, new ItemStack(Blocks.SAND));
        new SoilBuilder("zen_test:ore_soil", true, soils).variant(ore(oreName)).register();
        coordinator.finish(loader, true);
        soils.apply(AgriCore.getSoils(), true);

        AgriSoilRegistry registry = new AgriSoilRegistry();
        registry.add(new JsonSoil(AgriCore.getSoils().getSoil("zen_test:ore_soil")));
        assertTrue(registry.contains(Blocks.DIRT.getDefaultState()));
        assertTrue(registry.contains(Blocks.SAND.getDefaultState()));
        assertFalse(registry.contains(Blocks.FARMLAND.getDefaultState()));
    }

    @Test
    void scriptedOreSeedsAcceptMultipleMembersButOreProductsRemainConcrete() {
        String oreName = "agricraftZenSeedAndProductAlternatives";
        OreDictionary.registerOre(oreName, new ItemStack(Items.WHEAT_SEEDS));
        OreDictionary.registerOre(oreName, new ItemStack(Items.BEETROOT_SEEDS));
        new PlantBuilder("zen_test:ore_seed", true, plants).seed(ore(oreName))
                .product(ore(oreName), 2, 2, 1, true).register();
        coordinator.finish(loader, true);
        plants.apply(AgriCore.getPlants(), true);
        JsonPlant plant = new JsonPlant(AgriCore.getPlants().getPlant("zen_test:ore_seed"));
        AgriApi.getPlantRegistry().add(plant);
        try {
            SeedWrapper wrapper = new SeedWrapper();
            assertEquals(plant, wrapper.valueOf(new ItemStack(Items.WHEAT_SEEDS)).get().getPlant());
            assertEquals(plant, wrapper.valueOf(new ItemStack(Items.BEETROOT_SEEDS)).get().getPlant());
            assertFalse(wrapper.accepts(new ItemStack(Items.PUMPKIN_SEEDS)));

            List<ItemStack> products = new ArrayList<>();
            plant.getHarvestProducts(products::add, null, null, new Random(0));
            assertEquals(1, products.size());
            assertEquals(Items.WHEAT_SEEDS, products.get(0).getItem());
            assertEquals(2, products.get(0).getCount());
        } finally {
            AgriApi.getPlantRegistry().remove(plant);
        }
    }

    @Test
    void legacyMutationIdsAreDerivedFromJsonPaths() {
        AgriMutation botania = new AgriMutation(0.5, "child", "a", "b",
                "mod_Botania/mutations/botania_black_mutation.json", true);
        AgriMutation vanilla = new AgriMutation(0.5, "child", "a", "b",
                "vanilla/mutations/carrot_mutation.json", true);
        assertEquals("botania:botania_black_mutation", botania.getId());
        assertEquals("minecraft:carrot_mutation", vanilla.getId());
    }

    @Test
    void loaderErrorRollsBackDefinitionsAcrossAllDomains() {
        new SoilBuilder("zen_test:rolled_soil", true, soils)
                .variant(item(new ItemStack(Blocks.DIRT))).register();
        new PlantBuilder("zen_test:rolled_plant", true, plants).name("Rolled").register();
        new MutationBuilder("zen_test:rolled_mutation", true, mutations)
                .child("zen_test:child").parents("zen_test:parent_a", "zen_test:parent_b").register();
        new FertilizerBuilder("zen_test:rolled_fertilizer", fertilizers)
                .item(item(new ItemStack(Items.DYE, 1, 14))).growthTick().register();
        coordinator.error();
        coordinator.finish(loader, true);

        assertTrue(coordinator.take(SoilPatch.class).isEmpty());
        assertTrue(coordinator.take(PlantPatch.class).isEmpty());
        assertTrue(coordinator.take(MutationPatch.class).isEmpty());
        assertTrue(coordinator.take(FertilizerPatch.class).isEmpty());
        assertFalse(AgriCore.getSoils().hasSoil("zen_test:rolled_soil"));
        assertFalse(AgriCore.getPlants().hasPlant("zen_test:rolled_plant"));
        assertNull(AgriCore.getMutations().getMutationById("zen_test:rolled_mutation"));
    }

    @Test
    void scriptedFertilizerMatchesStaticStackAndExposesMutationPermission() {
        AgriApi.getFertilizerRegistry().registerAdapter(BonemealWrapper.INSTANCE);
        new FertilizerBuilder("zen_test:mutation_fertilizer", fertilizers)
                .item(item(new ItemStack(Items.DYE, 1, 15))).growthTick()
                .canTriggerMutation(true).consume(2).particle("bonemeal").register();
        coordinator.finish(loader, true);
        fertilizers.apply(true);

        IAgriFertilizer fertilizer = AgriApi.getFertilizerRegistry()
                .valueOf(new ItemStack(Items.DYE, 1, 15)).orElse(null);
        assertNotNull(fertilizer);
        assertTrue(fertilizer.canTriggerMutation());
        assertTrue(fertilizer instanceof ScriptedFertilizer);
        assertTrue(((ScriptedFertilizer) fertilizer).accepts(new ItemStack(Items.DYE, 1, 15)));
        assertFalse(((ScriptedFertilizer) fertilizer).accepts(new ItemStack(Items.DYE, 1, 14)));
    }

    @Test
    void scriptedFertilizerCanMatchAnExactOreDictionaryEntry() {
        String oreName = "agricraftZenFertilizerTest";
        OreDictionary.registerOre(oreName, new ItemStack(Items.GOLD_INGOT));
        OreDictionary.registerOre(oreName, new ItemStack(Items.IRON_INGOT));
        new FertilizerBuilder("zen_test:ore_fertilizer", fertilizers)
                .item(ore(oreName)).growthTick().register();
        coordinator.finish(loader, true);
        fertilizers.apply(true);

        assertTrue(AgriApi.getFertilizerRegistry().hasAdapter(new ItemStack(Items.GOLD_INGOT)));
        assertTrue(AgriApi.getFertilizerRegistry().hasAdapter(new ItemStack(Items.IRON_INGOT)));
        assertFalse(AgriApi.getFertilizerRegistry().hasAdapter(new ItemStack(Items.DIAMOND)));
    }

    private static void resetCore() {
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new ModValidator(),
                new ModConverter(), new AgriDefaultConfig());
    }

    private static ScriptLoader loader(String name) {
        ScriptLoader loader = new ScriptLoader(name);
        loader.setMainName(name);
        return loader;
    }

    private static IItemStack item(ItemStack stack) {
        return (IItemStack) Proxy.newProxyInstance(IItemStack.class.getClassLoader(), new Class<?>[]{IItemStack.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getInternal")) return stack;
                    if (method.getName().equals("hasTransformers") || method.getName().equals("hasNewTransformers")) return false;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 1;
                    if (java.util.List.class.isAssignableFrom(method.getReturnType())) return Collections.emptyList();
                    return null;
                });
    }

    private static IOreDictEntry ore(String name) {
        return (IOreDictEntry) Proxy.newProxyInstance(IOreDictEntry.class.getClassLoader(), new Class<?>[]{IOreDictEntry.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getName")) return name;
                    if (method.getName().equals("hasTransformers") || method.getName().equals("hasNewTransformers")) return false;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 1;
                    if (java.util.List.class.isAssignableFrom(method.getReturnType())) return Collections.emptyList();
                    return null;
                });
    }
}
