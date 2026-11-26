package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.agricraft.agricore.json.AgriLoader;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.plant.AgriStack;
import com.agricraft.agricore.plant.AgriTexture;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.api.v1.util.MethodResult;
import com.infinityraider.agricraft.compat.computer.methods.MethodGetGrowthStage;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.core.ModConverter;
import com.infinityraider.agricraft.core.ModValidator;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import com.infinityraider.agricraft.farming.cropstate.CropRemoveReason;
import com.infinityraider.agricraft.farming.cropstate.CropScriptHooks;
import com.infinityraider.agricraft.init.AgriItems;
import com.infinityraider.agricraft.items.ItemAgriSeed;
import com.infinityraider.agricraft.items.ItemTrowel;
import com.infinityraider.agricraft.reference.AgriNBT;
import com.infinityraider.agricraft.renderers.PlantRenderer;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import com.mojang.authlib.GameProfile;
import crafttweaker.runtime.ScriptLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CropDynamicStagesTest {
    private static final String PLANT_ID = "m3:dynamic";
    private static final String MODIFIER = "stage_count";
    private static final BlockPos SOURCE = new BlockPos(10, 64, 10);
    private static final BlockPos DESTINATION = SOURCE.east();

    private PlantScriptRegistry plants;
    private CropEventRegistry events;
    private ScriptLoader loader;
    private TestWorld world;
    private int originalTrowelDebuff;

    @BeforeEach
    void setUp() {
        Bootstrap.register();
        originalTrowelDebuff = ItemTrowel.trowelDebuff;
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new ModValidator(),
                new ModConverter(), new AgriDefaultConfig());
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                new ArrayList<>(Collections.singletonList(new AgriStack("minecraft:farmland")))));
        CoreHandler.initSoils();
        AgriApi.getStatRegistry().registerAdapter(new PlantStats());
        AgriApi.getSeedRegistry().registerAdapter((ItemAgriSeed) AgriItems.getInstance().AGRI_SEED);
        plants = new PlantScriptRegistry();
        events = plants.getEventRegistry();
        loader = new ScriptLoader("m3_runtime_test");
        loader.setMainName("m3_runtime_test");
        plants.begin(loader, false);
        world = new TestWorld();
    }

    @AfterEach
    void tearDown() {
        ItemTrowel.trowelDebuff = originalTrowelDebuff;
        CropScriptHooks.reset();
        AgriApi.getPlantRegistry().get(PLANT_ID).ifPresent(AgriApi.getPlantRegistry()::remove);
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
    }

    @Test
    void startupStageCountIsIndependentOfTexturesAndJsonDefaultsToTextureCount() {
        create(PLANT_ID).growthStages(20).register();
        new PlantBuilder(PLANT_ID, false, plants).growthChance(1).register();
        create("m3:wide").plantTextures(textures(64)).register();
        create("m3:too_many_textures").plantTextures(textures(65)).register();
        create("m3:zero").growthStages(0).register();
        create("m3:too_many_stages").growthStages(65).register();
        applyPlants();

        AgriPlant plant = AgriCore.getPlants().getPlant(PLANT_ID);
        assertEquals(8, plant.getTexture().getTextureCount());
        assertEquals(20, plant.getGrowthStages());
        assertEquals(20, AgriLoader.GSON.fromJson(AgriLoader.GSON.toJson(plant), AgriPlant.class).getGrowthStages());
        assertEquals(64, AgriCore.getPlants().getPlant("m3:wide").getGrowthStages());
        assertFalse(AgriCore.getPlants().hasPlant("m3:too_many_textures"));
        assertFalse(AgriCore.getPlants().hasPlant("m3:zero"));
        assertFalse(AgriCore.getPlants().hasPlant("m3:too_many_stages"));

        String legacy = AgriLoader.GSON.toJson(new AgriPlant());
        assertFalse(legacy.contains("growth_stages"));
        AgriPlant loaded = AgriLoader.GSON.fromJson(legacy, AgriPlant.class);
        assertNull(loaded.getRawGrowthStages());
        assertEquals(8, loaded.getGrowthStages());
    }

    @Test
    void matureCropsStayLockedAcrossShrinkAndPenaltyAndOneStageMaturesImmediately() {
        TileEntityCrop crop = cropAt(7);
        assertFalse(crop.hasScriptState());
        changeStages(crop, 4);
        assertStage(crop, 3, 4, 8.0, true);
        restoreStages(crop);
        assertStage(crop, 7, 8, 8.0, true);
        changeStages(crop, 12);
        assertStage(crop, 11, 12, 12.0, true);
        crop.setGrowthStage(0);
        changeStages(crop, 1);
        assertStage(crop, 0, 1, 8.0, true);
    }

    @Test
    void growthStageModifiersApplyPriorityThenAddAndMultiplyWithFloorAndClamp() {
        TileEntityCrop crop = cropAt(0);
        edit(crop, context -> {
            context.getModifiers().setGrowthStages("higher", "SET", 10.0, 1);
            context.getModifiers().setGrowthStages("later", "SET", 30.0);
            context.getModifiers().setGrowthStages("additive", "ADD", 2.5);
            context.getModifiers().setGrowthStages("scale", "MULTIPLY", 1.5);
            assertTrue(context.getModifiers().hasGrowthStages("higher"));
            assertEquals(18, context.getGrowthStages());
            context.getModifiers().setGrowthStages("scale", "MULTIPLY", 10.0);
            assertEquals(64, context.getGrowthStages());
            context.getModifiers().setGrowthStages("scale", "MULTIPLY", 0.0);
            assertEquals(1, context.getGrowthStages());
        });
        assertStage(crop, 0, 1, 8.0, true);
    }

    @Test
    void growthTickDoesNotAdvanceAgainWhenCallbackMakesCropMature() {
        create(PLANT_ID).onGrowthCheck(event -> {
            event.getCrop().getModifiers().setGrowthStages(MODIFIER, "SET", 1);
            event.setGrowthStep(Integer.MAX_VALUE);
        }).register();
        applyPlants();
        TileEntityCrop crop = seededCrop(0);
        assertEquals(MethodResult.FAIL, crop.onGrowthTick());
        assertStage(crop, 0, 1, 8.0, true);
    }

    @Test
    void penaltyZonePreservesAbsoluteStepsAndMaturesWhenProgressExceedsBase() {
        TileEntityCrop crop = cropAt(5);
        changeStages(crop, 12);
        assertStage(crop, 5, 12, 6.0, false);
        restoreStages(crop);
        assertStage(crop, 5, 8, 6.0, false);

        changeStages(crop, 12);
        grow(crop, 4);
        assertStage(crop, 9, 12, 10.0, false);
        restoreStages(crop);
        assertStage(crop, 7, 8, 10.0, true);

        changeStages(crop, 12);
        crop.setGrowthStage(9);
        changeStages(crop, 4);
        assertStage(crop, 3, 4, 10.0, true);
    }

    @Test
    void shrinkRoundsDownAndRestoresCanonicalStepsLosslessly() {
        TileEntityCrop crop = cropAt(5);
        changeStages(crop, 4);
        assertStage(crop, 2, 4, 6.0, false);
        restoreStages(crop);
        assertStage(crop, 5, 8, 6.0, false);

        crop.setGrowthStage(6);
        changeStages(crop, 4);
        assertStage(crop, 2, 4, 7.0, false);
        edit(crop, context -> context.getModifiers().clear());
        assertStage(crop, 6, 8, 7.0, false);

        changeStages(crop, 4);
        assertTrue(crop.isFertile());
        crop.applyGrowthTick();
        assertStage(crop, 3, 4, 8.0, true);
        restoreStages(crop);
        assertStage(crop, 7, 8, 8.0, true);

        crop.setGrowthStage(0);
        changeStages(crop, 4);
        crop.applyGrowthTick();
        assertStage(crop, 1, 4, 4.0, false);
        edit(crop, context -> context.getModifiers().remove(MODIFIER));
        assertStage(crop, 3, 8, 4.0, false);
    }

    @Test
    void harvestResetAndClipperUnlockOnlyWhenLeavingFinalStage() {
        create(PLANT_ID).onHarvestPrepare(event -> event.setResetStage(
                event.getCrop().getData().getInt("reset", 0))).register();
        applyPlants();
        TileEntityCrop crop = seededCrop(7);
        changeStages(crop, 12);
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(ignored -> { }, null));
        assertStage(crop, 0, 12, 1.0, false);

        edit(crop, context -> {
            context.setStage(context.getMaxStage());
            context.getData().setInt("reset", context.getMaxStage());
        });
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(ignored -> { }, null));
        assertStage(crop, 11, 12, 12.0, true);
        EntityPlayer player = player();
        assertEquals(EnumActionResult.SUCCESS, use(AgriItems.getInstance().CLIPPER, player, SOURCE));
        assertStage(crop, 10, 12, 11.0, false);
    }

    @Test
    void trowelDebuffUnlocksAStoredMatureCropAndZeroDebuffPreservesTheLock() {
        create(PLANT_ID).keepDataOnTrowel(true).register();
        applyPlants();
        for (int debuff : new int[]{0, 1}) {
            ItemTrowel.trowelDebuff = debuff;
            TileEntityCrop source = seededCrop(7);
            changeStages(source, 4);
            assertTrue(source.isMature());
            EntityPlayer player = player();
            TileEntityCrop destination = transplant(player);
            assertStage(destination, 3 - debuff, 4, debuff == 0 ? 8.0 : 6.0, debuff == 0);
        }
    }

    @Test
    void trowelPreservesLosslessProgressAndPlantCallbackCanOverrideCarriedStage() {
        create(PLANT_ID).keepDataOnTrowel(true).onPlant(event -> {
            CropContext context = event.getCrop();
            context.getData().setInt("carried_stage", context.getStage());
            if (context.getData().getBool("edit_on_plant", false)) context.setStage(0);
        }).register();
        applyPlants();
        ItemTrowel.trowelDebuff = 0;

        TileEntityCrop source = seededCrop(6);
        changeStages(source, 4);
        TileEntityCrop destination = transplant(player());
        assertEquals(2, destination.snapshotScriptState().getCustomData().getInteger("carried_stage"));
        assertStage(destination, 2, 4, 7.0, false);
        restoreStages(destination);
        assertStage(destination, 6, 8, 7.0, false);

        source = seededCrop(7);
        changeStages(source, 4);
        edit(source, context -> context.getData().setBool("edit_on_plant", true));
        destination = transplant(player());
        assertEquals(3, destination.snapshotScriptState().getCustomData().getInteger("carried_stage"));
        assertStage(destination, 0, 4, 1.0, false);
    }

    @Test
    void failedAndTemporaryStageEditsRollBackBeforeTheNextCallback() {
        create(PLANT_ID)
                .onGrowthCheck(event -> {
                    event.getCrop().getModifiers().setGrowthStages(MODIFIER, "SET", 12);
                    event.getCrop().setStage(11);
                    event.getCrop().setRenderStage(4);
                    throw new IllegalStateException("reject stage edits");
                })
                .onGrowthCheck(event -> {
                    event.getCrop().setStage(4);
                    event.getModifiers().setGrowthStages("temporary", "ADD", 3);
                })
                .onGrowthCheck(event -> {
                    CropContext context = event.getCrop();
                    context.getData().setInt("stage", context.getStage());
                    context.getData().setInt("effective", context.getGrowthStages());
                    context.getData().setInt("frame", context.getRenderStage());
                }).register();
        applyPlants();

        TileEntityCrop crop = seededCrop(2);
        events.onGrowthCheck(crop, CropGrowthSource.NATURAL, null, true);
        CropInstanceState state = crop.snapshotScriptState();
        assertEquals(2, state.getCustomData().getInteger("stage"));
        assertEquals(8, state.getCustomData().getInteger("effective"));
        assertEquals(2, state.getCustomData().getInteger("frame"));
        assertEquals(-1, state.getRenderStageOverride());
        assertTrue(state.getModifiers().isEmpty());
        assertStage(crop, 2, 8, 0.0, false);
        assertEquals(2, events.getErrorLimiter().getTotalReported());
    }

    @Test
    void explicitDraftStageEditsAreVisibleInTileNbtButOnRemoveIgnoresThem() {
        create(PLANT_ID).onRemove(event -> {
            event.getCrop().setStage(0);
            event.getCrop().clearRenderStage();
            event.getCrop().setRenderStage(0);
            event.getCrop().getData().setBool("remove_ran", true);
        }).register();
        applyPlants();
        TileEntityCrop crop = seededCrop(0);
        edit(crop, context -> {
            context.getModifiers().setGrowthStages(MODIFIER, "SET", 12);
            context.setStage(99);
            context.setRenderStage(2);
            assertEquals(11, context.getTileNbt().memberGet(AgriNBT.META).asInt());
            assertEquals(2, context.getTileNbt().memberGet(CropInstanceState.NBT_STAGE).memberGet("r").asInt());
        });
        events.onRemove(crop, CropRemoveReason.TROWEL, null);
        assertTrue(crop.snapshotScriptState().getCustomData().getBoolean("remove_ran"));
        assertStage(crop, 11, 12, 12.0, true);
        assertEquals(2, crop.getMappedRenderStage());
        assertFalse(crop.isVisuallyMature());
        edit(crop, context -> {
            context.setStage(-5);
            context.clearRenderStage();
            assertFalse(context.isMatureLocked());
            assertEquals(0, context.getRenderStage());
        });
        assertStage(crop, 0, 12, 1.0, false);
        assertEquals(-1, crop.snapshotScriptState().getRenderStageOverride());
    }

    @Test
    void textureFramesNeverWrapAndStemFruitDependsOnVisualMaturity() {
        for (int stages : new int[]{20, 64}) {
            int lastFrame = 0;
            for (int stage = 0; stage < stages; stage++) {
                int frame = AgriTexture.mapStageToTextureIndex(stage, stages, false, 8);
                assertEquals(stage * 7 / (stages - 1), frame);
                assertTrue(frame >= lastFrame);
                lastFrame = frame;
            }
            assertEquals(7, AgriTexture.mapStageToTextureIndex(0, stages, true, 8));
        }
        assertEquals(7, AgriTexture.mapStageToTextureIndex(0, 1, false, 8));
        assertEquals(0, AgriTexture.mapStageToTextureIndex(63, 64, true, 1));
        create(PLANT_ID).growthStages(20).plantTextures(textures(8)).register();
        applyPlants();
        JsonPlant plant = new JsonPlant(AgriCore.getPlants().getPlant(PLANT_ID));
        assertEquals(new ResourceLocation("minecraft:blocks/wheat_stage_2"), plant.getPrimaryPlantTexture(7));
        assertEquals(new ResourceLocation("minecraft:blocks/wheat_stage_7"), plant.getPrimaryPlantTextureByFrame(7));
        assertEquals(plant.getPrimaryPlantTextureByFrame(7), plant.getPrimaryPlantTexture(99));
        AgriTexture texture = AgriCore.getPlants().getPlant(PLANT_ID).getTexture();
        assertEquals(textures(8)[7], texture.getPlantTexture(9));
        assertEquals(textures(8)[0], texture.getPlantTextureByIndex(-1));
        for (int frames : new int[]{4, 8, 20}) {
            assertEquals(0, PlantRenderer.computeStemRenderStage(0, frames, false));
            assertEquals((frames - 2) * 7 / (frames - 1), PlantRenderer.computeStemRenderStage(frames - 2, frames, false));
            assertEquals(6, PlantRenderer.computeStemRenderStage(frames - 1, frames, false));
            assertEquals(7, PlantRenderer.computeStemRenderStage(frames - 1, frames, true));
        }
    }

    @Test
    void clientSyncKeepsVisualParityAndDiskRoundTripKeepsCanonicalProgress() {
        TileEntityCrop crop = cropAt(6);
        edit(crop, context -> {
            context.getModifiers().setGrowthStages(MODIFIER, "SET", 4);
            context.getTooltips().set("tip", "Stage tracked");
            context.getData().setInt("private", 9);
            context.setRenderStage(7);
        });
        assertSynced(crop, "75%", false);
        TileEntityCrop loaded = tile(DESTINATION);
        loaded.readTileNBT(crop.writeToNBT(new NBTTagCompound()));
        assertStage(loaded, 2, 4, 7.0, false);
        restoreStages(loaded);
        assertStage(loaded, 6, 8, 7.0, false);
        crop.applyGrowthTick();
        assertSynced(crop, "agricraft_tooltip.mature", true);
    }

    @Test
    void legacySaveIsAllocationFreeUntilFirstModifierAndLocksIfAlreadyMature() {
        TileEntityCrop crop = cropAt(6);
        crop.applyGrowthTick();
        assertTrue(crop.isMature());
        assertFalse(crop.hasScriptState());
        NBTTagCompound oldSave = crop.writeToNBT(new NBTTagCompound());
        assertFalse(oldSave.hasKey(CropInstanceState.NBT_STAGE));
        TileEntityCrop loaded = tile(DESTINATION);
        loaded.readTileNBT(oldSave);
        assertFalse(loaded.hasScriptState());
        changeStages(loaded, 12);
        assertStage(loaded, 11, 12, 12.0, true);
    }

    @Test
    void matureLockedSaveAlignsToUpdatedBaseStagesAndTrowelDropClampsOnPlantStage() {
        create(PLANT_ID).keepDataOnTrowel(false).onPlant(event -> {
            event.getCrop().getData().setInt("seen_stage", event.getCrop().getStage());
            event.getCrop().getData().setBool("seen_mature", event.getCrop().isMature());
        }).register();
        applyPlants();
        ItemTrowel.trowelDebuff = 0;

        TileEntityCrop penalized = seededCrop(5);
        changeStages(penalized, 12);
        penalized.setGrowthStage(10);
        TileEntityCrop transplanted = transplant(player());
        assertEquals(7, transplanted.snapshotScriptState().getCustomData().getInteger("seen_stage"));
        assertTrue(transplanted.snapshotScriptState().getCustomData().getBoolean("seen_mature"));
        assertEquals(7, transplanted.getGrowthStage());

        TileEntityCrop mature = seededCrop(7);
        changeStages(mature, 12);
        restoreStages(mature);
        assertStage(mature, 7, 8, 12.0, true);
        NBTTagCompound diskTag = mature.writeToNBT(new NBTTagCompound());

        // Simulate a pack update raising base growthStages from 8 to 12 before loading the saved tile.
        AgriPlant raw = AgriCore.getPlants().getPlant(PLANT_ID);
        AgriPlant updated = new AgriPlant(raw.getId(), raw.getDefaultPlantName(), raw.getDefaultSeedName(),
                new ArrayList<>(raw.getSeedItems()), raw.getDescription(), raw.canBonemeal(), raw.getTier(),
                raw.getGrowthChance(), raw.getGrowthBonus(), 12, raw.isWeedable(), raw.isAgressive(),
                raw.getSpreadChance(), raw.getSpawnChance(), raw.getGrassDropChance(), raw.getSeedDropChance(),
                raw.getSeedDropBonus(), raw.getProducts(), raw.getRequirement(), raw.getTexture(),
                raw.getPath(), raw.isEnabled());
        AgriApi.getPlantRegistry().remove(AgriApi.getPlantRegistry().get(PLANT_ID).get());
        AgriApi.getPlantRegistry().add(new JsonPlant(updated));

        TileEntityCrop reloaded = tile(DESTINATION);
        reloaded.readTileNBT(diskTag);
        assertEquals(11, reloaded.getGrowthStage());
        assertEquals(12, reloaded.getEffectiveGrowthStages());
        assertTrue(reloaded.isMature());
    }

    @Test
    void computersReportProgressUsingEffectiveStageCountAndMatureLock() {
        TileEntityCrop crop = cropAt(5);
        changeStages(crop, 12);
        assertEquals(500.0 / 11.0, progress(crop));
        changeStages(crop, 4);
        assertEquals(200.0 / 3.0, progress(crop));
        crop.applyGrowthTick();
        changeStages(crop, 12);
        assertEquals(100.0, progress(crop));
        crop.setGrowthStage(0);
        changeStages(crop, 1);
        assertEquals(100.0, progress(crop));
    }

    private void assertSynced(TileEntityCrop crop, String progress, boolean locked) {
        NBTTagCompound sync = crop.getUpdateTag();
        NBTTagCompound stage = sync.getCompoundTag(CropInstanceState.NBT_STAGE);
        assertEquals(locked ? 3 : 2, stage.getKeySet().size());
        assertEquals(4, stage.getInteger("e"));
        assertEquals(locked, stage.getBoolean("m"));
        assertEquals(7, stage.getInteger("r"));
        assertFalse(stage.hasKey("c"));
        assertTrue(sync.hasKey(CropInstanceState.NBT_TOOLTIPS));
        assertFalse(sync.hasKey(CropInstanceState.NBT_CUSTOM_DATA));
        assertFalse(sync.hasKey(CropInstanceState.NBT_MODIFIERS));
        TileEntityCrop client = new TestCrop();
        client.readTileNBT(sync);
        assertEquals(crop.getEffectiveGrowthStages(), client.getEffectiveGrowthStages());
        assertEquals(crop.isMature(), client.isMature());
        assertEquals(crop.getMappedRenderStage(), client.getMappedRenderStage());
        client.setWorld(world);
        client.setPos(crop.getPos());
        List<String> serverInfo = new ArrayList<>();
        List<String> clientInfo = new ArrayList<>();
        crop.addDisplayInfo(serverInfo::add);
        client.addDisplayInfo(clientInfo::add);
        assertEquals(serverInfo, clientInfo);
        assertTrue(clientInfo.stream().anyMatch(line -> line.endsWith(progress)));
    }

    private static double progress(TileEntityCrop crop) {
        class ComputerMethod extends MethodGetGrowthStage {
            double read(TileEntityCrop tile) { return (double) onMethodCalled(tile)[0]; }
        }
        return new ComputerMethod().read(crop);
    }

    private PlantBuilder create(String id) {
        return new PlantBuilder(id, true, plants).soil("farmland_soil").growthChance(1);
    }

    private void applyPlants() {
        plants.finish(loader, true);
        plants.apply(AgriCore.getPlants(), false);
        events.applyGlobal(true);
        AgriPlant raw = AgriCore.getPlants().getPlant(PLANT_ID);
        if (raw != null) AgriApi.getPlantRegistry().add(new JsonPlant(raw));
    }

    private TileEntityCrop cropAt(int stage) {
        create(PLANT_ID).register();
        applyPlants();
        return seededCrop(stage);
    }

    private TileEntityCrop seededCrop(int stage) {
        TileEntityCrop tile = tile(SOURCE);
        tile.setSeed(new AgriSeed(AgriApi.getPlantRegistry().get(PLANT_ID).get(), new PlantStats()));
        tile.setGrowthStage(stage);
        return tile;
    }

    private TileEntityCrop tile(BlockPos pos) {
        TileEntityCrop tile = new TestCrop();
        tile.setWorld(world);
        tile.setPos(pos);
        world.tiles.put(pos, tile);
        return tile;
    }

    private EntityPlayer player() {
        return new EntityPlayer(world, new GameProfile(UUID.randomUUID(), "Gardener")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
    }

    private TileEntityCrop transplant(EntityPlayer player) {
        Item trowel = AgriItems.getInstance().TROWEL;
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(trowel));
        TileEntityCrop destination = tile(DESTINATION);
        assertEquals(EnumActionResult.SUCCESS, use(trowel, player, SOURCE));
        assertEquals(EnumActionResult.SUCCESS, use(trowel, player, DESTINATION));
        return destination;
    }

    private EnumActionResult use(Item item, EntityPlayer player, BlockPos pos) {
        return item.onItemUse(player, world, pos, EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0);
    }

    private static void assertStage(TileEntityCrop crop, int stage, int effective, double canonical, boolean locked) {
        assertEquals(stage, crop.getGrowthStage());
        assertEquals(effective, crop.getEffectiveGrowthStages());
        assertEquals(canonical, crop.snapshotScriptState().getCanonicalStep());
        assertEquals(locked, crop.snapshotScriptState().isMatureLocked());
        assertEquals(locked, crop.isMature());
    }

    private static void edit(TileEntityCrop crop, Consumer<CropContext> edit) {
        CropInstanceState state = crop.snapshotScriptState();
        CropContext context = new CropContext(crop, null, state);
        edit.accept(context);
        crop.commitScriptStateAndStage(state, context.getStage());
    }

    private static void changeStages(TileEntityCrop crop, int count) {
        edit(crop, context -> context.getModifiers().setGrowthStages(MODIFIER, "SET", count));
    }

    private static void restoreStages(TileEntityCrop crop) {
        edit(crop, context -> context.getModifiers().removeGrowthStages(MODIFIER));
    }

    private static void grow(TileEntityCrop crop, int delta) {
        CropEventRegistry dispatcher = new CropEventRegistry();
        CropGrowthCheckHandler handler = event -> event.setGrowthStep(delta);
        dispatcher.registerPlantPatch(PLANT_ID, false, Collections.singletonList(new CropEventRegistry.ListenerEntry(
                CropEventRegistry.EventKind.GROWTH_CHECK, handler, "test", PLANT_ID)), null);
        assertEquals(MethodResult.SUCCESS, crop.onGrowthTick());
    }

    private static String[] textures(int count) {
        String[] textures = new String[count];
        Arrays.setAll(textures, frame -> "minecraft:blocks/wheat_stage_" + frame % 8);
        return textures;
    }

    private static class TestCrop extends TileEntityCrop {
        @Override public void markForUpdate() { }
        @Override public void markDirty() { }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            writeTileNBT(tag);
            return tag;
        }
    }

    private static class TestWorld extends World {
        final Map<BlockPos, TileEntity> tiles = new HashMap<>();

        TestWorld() { super(null, null, new WorldProviderSurface(), new Profiler(), false); }

        @Override public IBlockState getBlockState(BlockPos pos) {
            return pos.getY() == 63 ? Blocks.FARMLAND.getDefaultState() : Blocks.AIR.getDefaultState();
        }
        @Override public TileEntity getTileEntity(BlockPos pos) { return tiles.get(pos); }
        @Override public boolean spawnEntity(Entity entity) { return true; }
        @Override public int getLightFromNeighbors(BlockPos pos) { return 15; }
        @Override public BlockPos getSpawnPoint() { return BlockPos.ORIGIN; }
        @Override protected IChunkProvider createChunkProvider() { throw new UnsupportedOperationException(); }
        @Override protected boolean isChunkLoaded(int chunkX, int chunkZ, boolean allowEmpty) { return true; }
    }
}
