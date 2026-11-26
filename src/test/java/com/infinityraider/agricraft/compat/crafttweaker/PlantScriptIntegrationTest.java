package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.*;
import com.agricraft.agricore.plant.*;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.mutation.IAgriMutation;
import com.infinityraider.agricraft.compat.jei.produce.ProduceRecipeWrapper;
import com.infinityraider.agricraft.compat.jei.mutation.MutationRecipeWrapper;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonHelper;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.core.ModConverter;
import com.infinityraider.agricraft.core.ModValidator;
import com.infinityraider.agricraft.network.json.JsonSerializer;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import crafttweaker.runtime.ScriptLoader;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.IRecipeWrapper;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.oredict.OreDictionary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlantScriptIntegrationTest {
    private PlantScriptRegistry registry;
    private ScriptLoader loader;

    @BeforeEach
    void setUp() {
        Bootstrap.register();
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new ModValidator(),
                new ModConverter(), new AgriDefaultConfig());
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                new ArrayList<>(Collections.singletonList(new AgriStack("minecraft:farmland")))));
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("plant_integration_test");
        registry.begin(loader, false);
    }

    @AfterEach
    void tearDown() {
        AgriApi.getPlantRegistry().all().stream().filter(plant -> plant.getId().startsWith("zen_test:"))
                .forEach(AgriApi.getPlantRegistry()::remove);
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
    }

    @Test
    void oneEightAndSixteenStagesReachTheApiRegistryWithTheirActualTextures() {
        for (int stages : new int[]{1, 8, 16}) {
            String[] textures = new String[stages];
            for (int stage = 0; stage < stages; stage++) textures[stage] = "example:blocks/plant/" + stage;
            create("stages_" + stages).texture("example:items/seed", textures).register();
        }
        apply();
        CoreHandler.initPlants();
        for (int stages : new int[]{1, 8, 16}) {
            com.infinityraider.agricraft.api.v1.plant.IAgriPlant plant =
                    AgriApi.getPlantRegistry().get("zen_test:stages_" + stages).get();
            assertEquals(stages, plant.getGrowthStages());
            for (int stage = 0; stage < stages; stage++) {
                assertEquals(new ResourceLocation("example:blocks/plant/" + stage), plant.getPrimaryPlantTexture(stage));
            }
        }
    }

    @Test
    void seedAndProductNbtSurviveScriptConversionAndJsonSynchronization() {
        ItemStack seed = new ItemStack(Items.WHEAT_SEEDS);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("quality", 42);
        seed.setTagCompound(tag);
        create("tagged").setSeeds(item(seed)).product(item(seed), 2, 2, 1, true).register();
        apply();

        JsonSerializer<AgriPlant> serializer = new JsonSerializer<>();
        ByteBuf buffer = Unpooled.buffer();
        AgriPlant synchronizedPlant;
        try {
            serializer.getWriter(AgriPlant.class).writeData(buffer, AgriCore.getPlants().getPlant("zen_test:tagged"));
            synchronizedPlant = serializer.getReader(AgriPlant.class).readData(buffer);
        } finally {
            buffer.release();
        }
        JsonPlant plant = new JsonPlant(synchronizedPlant);
        assertEquals(42, plant.getSeed().getTagCompound().getInteger("quality"));
        assertEquals("zen_test:tagged", plant.getSeed().getTagCompound().getString("agri_seed"));
        List<ItemStack> products = new ArrayList<>();
        plant.getPossibleProducts(products::add);
        assertEquals(1, products.size());
        assertEquals(42, products.get(0).getTagCompound().getInteger("quality"));
        assertEquals(42, seed.getTagCompound().getInteger("quality"));
    }

    @Test
    void exactOreConditionChecksTheFullRequestedBlockCount() {
        OreDictionary.registerOre("agricraftZenConditionIron", new ItemStack(Blocks.IRON_BLOCK));
        OreDictionary.registerOre("agricraftZenConditionIron", new ItemStack(Blocks.IRON_ORE));
        OreDictionary.registerOre("agricraftZenConditionIron", new ItemStack(Items.IRON_INGOT));
        OreDictionary.registerOre("agricraftZenConditionShared", new ItemStack(Blocks.IRON_BLOCK));
        OreDictionary.registerOre("agricraftZenConditionShared", new ItemStack(Blocks.GOLD_BLOCK));
        IOreDictEntry ore = (IOreDictEntry) Proxy.newProxyInstance(IOreDictEntry.class.getClassLoader(),
                new Class<?>[]{IOreDictEntry.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getName")) return "agricraftZenConditionIron";
                    if (method.getReturnType() == boolean.class) return false;
                    return null;
                });
        create("condition").condition(ore, 2, 0, -2, 0, 1, -2, 0).register();
        create("condition_parent_a").register();
        create("condition_parent_b").register();
        apply();
        CoreHandler.initPlants();
        com.infinityraider.agricraft.api.v1.plant.IAgriPlant plant = AgriApi.getPlantRegistry().get("zen_test:condition").get();
        BlockPos crop = new BlockPos(10, 64, 10);
        assertFalse(plant.getGrowthRequirement().hasValidConditions(
                world(Blocks.IRON_BLOCK.getDefaultState(), Blocks.GOLD_BLOCK.getDefaultState()), crop));
        assertTrue(plant.getGrowthRequirement().hasValidConditions(
                world(Blocks.IRON_BLOCK.getDefaultState(), Blocks.IRON_ORE.getDefaultState()), crop));

        List<List<ItemStack>> produceInputs = jeiInputs(new ProduceRecipeWrapper(plant));
        assertEquals(3, produceInputs.size());
        assertOreAlternatives(produceInputs.get(2));
        IAgriMutation mutation = JsonHelper.wrap(new AgriMutation(0.5, "zen_test:condition", "zen_test:condition_parent_a",
                "zen_test:condition_parent_b", "test_mutation.json", true)).get();
        List<List<ItemStack>> mutationInputs = jeiInputs(new MutationRecipeWrapper(mutation));
        assertEquals(4, mutationInputs.size());
        assertOreAlternatives(mutationInputs.get(3));
    }

    private static void assertOreAlternatives(List<ItemStack> stacks) {
        assertEquals(2, stacks.size());
        assertEquals(new ItemStack(Blocks.IRON_BLOCK).getItem(), stacks.get(0).getItem());
        assertEquals(new ItemStack(Blocks.IRON_ORE).getItem(), stacks.get(1).getItem());
        assertTrue(stacks.stream().allMatch(stack -> stack.getCount() == 2));
    }

    @SuppressWarnings("unchecked")
    private static List<List<ItemStack>> jeiInputs(IRecipeWrapper wrapper) {
        AtomicReference<List<List<ItemStack>>> inputs = new AtomicReference<>();
        wrapper.getIngredients((IIngredients) Proxy.newProxyInstance(IIngredients.class.getClassLoader(),
                new Class<?>[]{IIngredients.class}, (proxy, method, args) -> {
                    if (method.getName().equals("setInputLists")) {
                        inputs.set((List<List<ItemStack>>) args[1]);
                    }
                    return null;
                }));
        return inputs.get();
    }

    @Test
    void zeroChanceProductsStayVisibleInJeiAndJournalButAreOrderedLastAndIdsSurviveSync() {
        create("ordered_products")
                .product(Plants.product(item(new ItemStack(Items.GOLD_INGOT)), 1, 1, 0.0, true).id("zero_gold"))
                .product(Plants.product(item(new ItemStack(Items.WHEAT)), 1, 2, 1.0, true).id("main_wheat"))
                .product(Plants.product(item(new ItemStack(Items.DIAMOND)), 1, 1, 0.0, true).id("zero_diamond"))
                .product(Plants.product(item(new ItemStack(Items.IRON_INGOT)), 1, 1, 0.25, true).id("bonus_iron"))
                .register();
        apply();

        JsonSerializer<AgriPlant> serializer = new JsonSerializer<>();
        ByteBuf buffer = Unpooled.buffer();
        AgriPlant synchronizedPlant;
        try {
            serializer.getWriter(AgriPlant.class).writeData(buffer, AgriCore.getPlants().getPlant("zen_test:ordered_products"));
            synchronizedPlant = serializer.getReader(AgriPlant.class).readData(buffer);
        } finally {
            buffer.release();
        }
        assertEquals("zero_gold", synchronizedPlant.getProducts().getAll().get(0).getId());
        assertEquals("main_wheat", synchronizedPlant.getProducts().getAll().get(1).getId());
        assertEquals("zero_diamond", synchronizedPlant.getProducts().getAll().get(2).getId());
        assertEquals("bonus_iron", synchronizedPlant.getProducts().getAll().get(3).getId());

        JsonPlant plant = new JsonPlant(synchronizedPlant);
        List<ItemStack> possible = new ArrayList<>();
        plant.getPossibleProducts(possible::add);
        assertEquals(4, possible.size());
        assertEquals(Items.WHEAT, possible.get(0).getItem());
        assertEquals(Items.IRON_INGOT, possible.get(1).getItem());
        assertEquals(Items.GOLD_INGOT, possible.get(2).getItem());
        assertEquals(Items.DIAMOND, possible.get(3).getItem());

        List<JsonPlant.PossibleProductInfo> infos = plant.getPossibleProductInfos();
        assertEquals(possible.size(), infos.size());
        assertEquals("main_wheat", infos.get(0).getId());
        assertEquals("bonus_iron", infos.get(1).getId());
        assertEquals("zero_gold", infos.get(2).getId());
        assertEquals("zero_diamond", infos.get(3).getId());
        assertEquals(1.0, infos.get(0).getChance());
        assertEquals(0.25, infos.get(1).getChance());
        assertEquals(0.0, infos.get(2).getChance());
        assertEquals(1, infos.get(0).getMin());
        assertEquals(2, infos.get(0).getMax());
        infos.get(0).getStack().setCount(42);
        assertEquals(possible.get(0).getCount(), infos.get(0).getStack().getCount());

        AtomicReference<List<ItemStack>> jeiOutputs = new AtomicReference<>();
        ProduceRecipeWrapper wrapper = new ProduceRecipeWrapper(plant);
        wrapper.getIngredients((IIngredients) Proxy.newProxyInstance(
                IIngredients.class.getClassLoader(),
                new Class<?>[]{IIngredients.class}, (proxy, method, args) -> {
                    if (method.getName().equals("setOutputs")) {
                        jeiOutputs.set((List<ItemStack>) args[1]);
                    }
                    return null;
                }));
        assertNotNull(jeiOutputs.get());
        assertEquals(4, jeiOutputs.get().size());
        assertEquals(Items.WHEAT, jeiOutputs.get().get(0).getItem());
        assertEquals(Items.IRON_INGOT, jeiOutputs.get().get(1).getItem());
        assertEquals(Items.GOLD_INGOT, jeiOutputs.get().get(2).getItem());
        assertEquals(Items.DIAMOND, jeiOutputs.get().get(3).getItem());
        for (int index = 0; index < infos.size(); index++) {
            assertEquals(infos.get(index).getId(), wrapper.getProductInfo(index).getId());
            assertTrue(ItemStack.areItemStacksEqual(jeiOutputs.get().get(index), wrapper.getProductInfo(index).getStack()));
        }
        assertNull(wrapper.getProductInfo(-1));
        assertNull(wrapper.getProductInfo(infos.size()));

        String chanceLabel = AgriCore.getTranslator().translate("agricraft_tooltip.productChance");
        String amountLabel = AgriCore.getTranslator().translate("agricraft_tooltip.productAmount");
        String conditional = AgriCore.getTranslator().translate("agricraft_tooltip.productConditional");
        assertEquals(Arrays.asList("\u00a77" + chanceLabel + ": \u00a7e100%", "\u00a77" + amountLabel + ": \u00a7f1-2"),
                JsonPlant.buildProductTooltipLines(infos.get(0)));
        assertEquals(Arrays.asList("\u00a77" + chanceLabel + ": \u00a780% \u00a77(" + conditional + ")",
                "\u00a77" + amountLabel + ": \u00a7f1"), JsonPlant.buildProductTooltipLines(infos.get(2)));
    }

    @Test
    void productChanceAndYieldFormattingClampAndTrim() {
        assertEquals("100%", JsonPlant.formatProductChance(1000.0));
        assertEquals("0%", JsonPlant.formatProductChance(0.0));
        assertEquals("0%", JsonPlant.formatProductChance(-0.5));
        assertEquals("0%", JsonPlant.formatProductChance(Double.NaN));
        assertEquals("0%", JsonPlant.formatProductChance(Double.POSITIVE_INFINITY));
        assertEquals("95%", JsonPlant.formatProductChance(0.95));
        assertEquals("12.5%", JsonPlant.formatProductChance(0.125));
        assertEquals("0.25%", JsonPlant.formatProductChance(0.0025));
        assertEquals("<0.01%", JsonPlant.formatProductChance(0.00005));
        assertEquals("1", JsonPlant.formatProductAmount(1, 1));
        assertEquals("1-3", JsonPlant.formatProductAmount(1, 3));
        assertEquals("3", JsonPlant.formatProductAmount(3, 1));
    }

    @Test
    void jsonMutationCanReferenceScriptPlantsInTheApiRegistry() {
        for (String id : Arrays.asList("parent_a", "parent_b", "child")) create(id).register();
        apply();
        CoreHandler.initPlants();
        AgriMutation mutation = new AgriMutation(0.5, "zen_test:child", "zen_test:parent_a",
                "zen_test:parent_b", "test_mutation.json", true);
        assertTrue(mutation.validate());
        IAgriMutation wrapped = JsonHelper.wrap(mutation).get();
        assertEquals("zen_test:child", wrapped.getChild().getId());
        assertEquals(2, wrapped.getParents().size());
        assertTrue(wrapped.hasParent(AgriApi.getPlantRegistry().get("zen_test:parent_a").get()));
    }

    private PlantBuilder create(String id) {
        return new PlantBuilder("zen_test:" + id, true, registry)
                .seed(item(new ItemStack(Items.WHEAT_SEEDS))).soil("farmland_soil");
    }

    private void apply() {
        registry.finish(loader, true);
        registry.apply(AgriCore.getPlants());
    }

    private static IItemStack item(ItemStack stack) {
        return (IItemStack) Proxy.newProxyInstance(IItemStack.class.getClassLoader(),
                new Class<?>[]{IItemStack.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getInternal")) return stack;
                    if (method.getReturnType() == boolean.class) return false;
                    return null;
                });
    }

    private static IBlockAccess world(IBlockState first, IBlockState second) {
        return (IBlockAccess) Proxy.newProxyInstance(IBlockAccess.class.getClassLoader(),
                new Class<?>[]{IBlockAccess.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getBlockState")) {
                        BlockPos pos = (BlockPos) args[0];
                        if (pos.equals(new BlockPos(10, 62, 10))) return first;
                        if (pos.equals(new BlockPos(11, 62, 10))) return second;
                        return Blocks.AIR.getDefaultState();
                    }
                    throw new AssertionError("Unexpected world access: " + method.getName());
                });
    }
}
