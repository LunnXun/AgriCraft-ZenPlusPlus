package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.plant.AgriStack;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropData;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropModifiers;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropPlayerView;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropTooltips;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveHandler;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.core.ModConverter;
import com.infinityraider.agricraft.core.ModValidator;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.cropstate.CropScriptHooks;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.runtime.providers.ScriptProviderCustom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CropEventsZenTest {

    @AfterEach
    void tearDown() {
        CropEventRegistry.INSTANCE.reset();
        CropScriptHooks.reset();
        ScriptTransactionCoordinator.GLOBAL.resetForTests();
        AgriApi.getPlantRegistry().get("example:zen_events").ifPresent(AgriApi.getPlantRegistry()::remove);
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(),
                new com.agricraft.agricore.defaults.AgriDefaultValidator(),
                new com.agricraft.agricore.defaults.AgriDefaultConverter(),
                new AgriDefaultConfig());
    }

    @Test
    void zenScriptCompilesAndExecutesGlobalAndPlantCropEventsEndToEnd() {
        ScriptTransactionCoordinator.GLOBAL.resetForTests();
        Bootstrap.register();
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new ModValidator(),
                new ModConverter(), new AgriDefaultConfig());
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                new ArrayList<>(Collections.singletonList(new AgriStack("minecraft:farmland")))));
        CoreHandler.initSoils();

        PlantData seedData = PlantData.defaults("example:zen_events");
        seedData.requirement = new com.agricraft.agricore.plant.AgriRequirement(
                Collections.singletonList("farmland_soil"), Collections.emptyList(), 0, 16);
        seedData.products = new AgriProductList(new ArrayList<>(Arrays.asList(
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 1, 1.0, true, "main"),
                new AgriProduct(new AgriStack("minecraft:gold_ingot", 0, false, false, ""), 1, 1, 0.0, true, "secret")
        )));
        AgriCore.getPlants().addPlant(seedData.toPlant());

        CropEventRegistry.INSTANCE.reset();
        CraftTweakerLifecycle.register();
        for (Class<?> cls : new Class<?>[]{
                Plants.class, PlantBuilder.class, PlantStack.class, PlantProduct.class,
                PlantProductModifier.class, PlantCondition.class, Crops.class,
                CropContext.class, CropData.class, CropModifiers.class, CropTooltips.class, CropPlayerView.class,
                CropPlantEvent.class, CropPlantHandler.class,
                CropInteractEvent.class, CropInteractHandler.class,
                CropFertilizeEvent.class, CropFertilizeHandler.class,
                CropGrowthCheckEvent.class, CropGrowthCheckHandler.class,
                CropGrownEvent.class, CropGrownHandler.class,
                CropHarvestPrepareEvent.class, CropHarvestPrepareHandler.class,
                CropHarvestedEvent.class, CropHarvestedHandler.class,
                CropRemoveEvent.class, CropRemoveHandler.class
        }) {
            CraftTweakerAPI.registerClass(cls);
        }

        ScriptProviderCustom provider = new ScriptProviderCustom("crop_events_zen_test");
        provider.add("crop_events_test.zs",
                "#loader crop_events_zen_test\n"
                        + "import mods.agricraft.Crops;\n"
                        + "import mods.agricraft.Plants;\n"
                        + "Crops.onGrown(function(event) {\n"
                        + "    event.crop.data.setString(\"grown_source\", event.source);\n"
                        + "    event.crop.data.setInt(\"grown_from\", event.fromStage);\n"
                        + "    event.crop.data.setInt(\"grown_to\", event.toStage);\n"
                        + "    event.crop.data.setInt(\"grown_delta\", event.delta);\n"
                        + "    event.crop.data.setBool(\"grown_mature\", event.becameMature);\n"
                        + "});\n"
                        + "Crops.onHarvestPrepare(function(event) {\n"
                        + "    event.crop.data.setInt(\"global_seen\", event.crop.x);\n"
                        + "    event.modifiers.setHarvestTrials(\"global_extra\", \"ADD\", 1.0);\n"
                        + "});\n"
                        + "Plants.modify(\"example:zen_events\")\n"
                        + "    .growthStages(12)\n"
                        + "    .keepDataOnTrowel(true)\n"
                        + "    .onPlant(function(event) {\n"
                        + "        event.crop.data.setString(\"origin\", event.source);\n"
                        + "        event.crop.tooltips.set(\"status\", \"Zen Active\");\n"
                        + "        event.crop.data.setInt(\"base_stages\", event.crop.baseGrowthStages);\n"
                        + "        event.crop.data.setInt(\"textures\", event.crop.textureCount);\n"
                        + "        event.crop.modifiers.setGrowthStages(\"penalty\", \"ADD\", 4.0, 2);\n"
                        + "        event.crop.data.setInt(\"penalty_stages\", event.crop.growthStages);\n"
                        + "        event.crop.setStage(event.crop.maxStage);\n"
                        + "        event.crop.data.setBool(\"mature\", event.crop.mature);\n"
                        + "        event.crop.data.setBool(\"locked\", event.crop.matureLocked);\n"
                        + "        event.crop.setRenderStage(3);\n"
                        + "        event.crop.data.setInt(\"override_frame\", event.crop.renderStage);\n"
                        + "        event.crop.modifiers.removeGrowthStages(\"penalty\");\n"
                        + "        event.crop.clearRenderStage();\n"
                        + "        event.crop.data.setInt(\"auto_frame\", event.crop.renderStage);\n"
                        + "        event.crop.data.setInt(\"restored_stage\", event.crop.stage);\n"
                        + "        event.crop.setStage(1);\n"
                        + "    })\n"
                        + "    .onGrowthCheck(function(event) {\n"
                        + "        event.modifiers.setGrowthChance(\"fast\", \"SET\", 1.0);\n"
                        + "        event.growthStep = 2;\n"
                        + "    })\n"
                        + "    .onGrown(function(event) {\n"
                        + "        event.crop.tooltips.set(\"status\", event.crop.data.getString(\"grown_source\", \"Missing\"));\n"
                        + "        event.crop.data.setInt(\"grown_stage\", event.crop.stage);\n"
                        + "        event.crop.setRenderStage(4);\n"
                        + "    })\n"
                        + "    .onHarvestPrepare(function(event) {\n"
                        + "        event.modifiers.setProductChance(\"secret\", \"unlock\", \"SET\", 1.0);\n"
                        + "        event.resetStage = 2;\n"
                        + "    })\n"
                        + "    .onHarvested(function(event) {\n"
                        + "        event.crop.data.setInt(\"harvest_count\", event.crop.data.getInt(\"harvest_count\", 0) + 1);\n"
                        + "    })\n"
                        + "    .register();\n");
        CraftTweakerAPI.tweaker.setScriptProvider(provider);
        CraftTweakerAPI.tweaker.loadScript(false, "crop_events_zen_test");

        ScriptRegistries.applyCoreData();
        CoreHandler.initPlants();

        assertTrue(CropEventRegistry.INSTANCE.shouldKeepDataOnTrowel("example:zen_events", false));

        World world = new World(null, null, new WorldProviderSurface(), new Profiler(), false) {
            @Override public IBlockState getBlockState(BlockPos pos) {
                return pos.getY() == 63 ? Blocks.FARMLAND.getDefaultState() : Blocks.AIR.getDefaultState();
            }
            @Override public int getLightFromNeighbors(BlockPos pos) { return 15; }
            @Override protected IChunkProvider createChunkProvider() { throw new UnsupportedOperationException(); }
            @Override protected boolean isChunkLoaded(int x, int z, boolean e) { return true; }
        };

        TileEntityCrop crop = new TileEntityCrop() {
            @Override public void markForUpdate() { }
            @Override public void markDirty() { }
        };
        crop.setWorld(world);
        crop.setPos(new BlockPos(12, 64, 15));

        JsonPlant plant = (JsonPlant) AgriApi.getPlantRegistry().get("example:zen_events").orElseThrow(AssertionError::new);
        assertEquals(com.infinityraider.agricraft.api.v1.util.MethodResult.SUCCESS,
                crop.onApplySeeds(new AgriSeed(plant, new PlantStats(1, 1, 1, true)), null));
        assertEquals("AUTOMATED", crop.snapshotScriptState().getCustomData().getString("origin"));
        assertEquals("Zen Active", crop.snapshotScriptState().getTooltips().get("status"));
        NBTTagCompound data = crop.snapshotScriptState().getCustomData();
        assertEquals(12, data.getInteger("base_stages"));
        assertEquals(8, data.getInteger("textures"));
        assertEquals(16, data.getInteger("penalty_stages"));
        assertTrue(data.getBoolean("mature"));
        assertTrue(data.getBoolean("locked"));
        assertEquals(3, data.getInteger("override_frame"));
        assertEquals(7, data.getInteger("auto_frame"));
        assertEquals(11, data.getInteger("restored_stage"));
        assertEquals(1, crop.getGrowthStage());
        assertFalse(crop.isMature());
        assertFalse(crop.snapshotScriptState().isMatureLocked());
        assertEquals(-1, crop.snapshotScriptState().getRenderStageOverride());

        // Growth check advances by growthStep = 2
        crop.onGrowthTick();
        assertEquals(3, crop.getGrowthStage());
        data = crop.snapshotScriptState().getCustomData();
        assertEquals("NATURAL", data.getString("grown_source"));
        assertEquals(1, data.getInteger("grown_from"));
        assertEquals(3, data.getInteger("grown_to"));
        assertEquals(2, data.getInteger("grown_delta"));
        assertTrue(data.hasKey("grown_mature"));
        assertFalse(data.getBoolean("grown_mature"));
        assertEquals(3, data.getInteger("grown_stage"));
        assertEquals("NATURAL", crop.snapshotScriptState().getTooltips().get("status"));
        assertEquals(4, crop.getMappedRenderStage());

        // Harvest with Global (+1 trial -> 2 trials) + Plant (unlock secret 0 -> 1.0, resetStage = 2)
        crop.setGrowthStage(11);
        List<ItemStack> drops = new ArrayList<>();
        crop.onHarvest(drops::add, null);

        int wheat = 0;
        int gold = 0;
        for (ItemStack stack : drops) {
            if (stack.getItem() == Items.WHEAT) wheat += stack.getCount();
            if (stack.getItem() == Items.GOLD_INGOT) gold += stack.getCount();
        }
        assertEquals(2, wheat);
        assertEquals(2, gold);
        assertEquals(2, crop.getGrowthStage());
        assertEquals(12, crop.snapshotScriptState().getCustomData().getInteger("global_seen"));
        assertEquals(1, crop.snapshotScriptState().getCustomData().getInteger("harvest_count"));
    }
}
