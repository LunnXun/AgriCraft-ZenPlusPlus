package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriRequirement;
import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.plant.AgriStack;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.api.v1.util.MethodResult;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropPlayerView;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.vanilla.BonemealWrapper;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.core.ModConverter;
import com.infinityraider.agricraft.core.ModValidator;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import com.infinityraider.agricraft.farming.cropstate.CropModifierTarget;
import com.infinityraider.agricraft.farming.cropstate.CropRemoveReason;
import com.infinityraider.agricraft.farming.cropstate.CropScriptHooks;
import com.infinityraider.agricraft.init.AgriItems;
import com.infinityraider.agricraft.items.ItemTrowel;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import com.mojang.authlib.GameProfile;
import crafttweaker.api.data.DataInt;
import crafttweaker.api.item.IItemStack;
import crafttweaker.runtime.ScriptLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.FakePlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CropEventRuntimeTest {
    private static final BlockPos POS_A = new BlockPos(10, 64, 10);
    private static final BlockPos POS_B = new BlockPos(11, 64, 10);

    private ScriptTransactionCoordinator coordinator;
    private CropEventRegistry events;
    private PlantScriptRegistry plants;
    private ScriptLoader loader;
    private TestWorld world;
    private boolean originalTrowelPreserve;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @BeforeEach
    void setUp() {
        originalTrowelPreserve = ItemTrowel.preserveScriptData;
        ItemTrowel.preserveScriptData = false;
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new ModValidator(),
                new ModConverter(), new AgriDefaultConfig());
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                new ArrayList<>(Collections.singletonList(new AgriStack("minecraft:farmland")))));
        CoreHandler.initSoils();
        AgriApi.getStatRegistry().registerAdapter(new PlantStats());
        AgriApi.getSeedRegistry().registerAdapter(new com.infinityraider.agricraft.compat.vanilla.SeedWrapper());
        AgriApi.getSeedRegistry().registerAdapter((com.infinityraider.agricraft.items.ItemAgriSeed) AgriItems.getInstance().AGRI_SEED);
        coordinator = new ScriptTransactionCoordinator();
        events = new CropEventRegistry(coordinator);
        plants = new PlantScriptRegistry(coordinator, events);
        loader = new ScriptLoader("m2_runtime_test");
        loader.setMainName("m2_runtime_test");
        coordinator.begin(loader, false);
        world = new TestWorld();
    }

    @AfterEach
    void tearDown() {
        ItemTrowel.preserveScriptData = originalTrowelPreserve;
        CropScriptHooks.reset();
        AgriApi.getPlantRegistry().all().stream()
                .filter(p -> p.getId().startsWith("m2:"))
                .forEach(AgriApi.getPlantRegistry()::remove);
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(),
                new com.agricraft.agricore.defaults.AgriDefaultValidator(),
                new com.agricraft.agricore.defaults.AgriDefaultConverter(),
                new AgriDefaultConfig());
    }

    private PlantBuilder createPlant(String id) {
        return new PlantBuilder(id, true, plants).soil("farmland_soil");
    }

    private PlantBuilder modifyPlant(String id) {
        return new PlantBuilder(id, false, plants);
    }

    private void commitAll() {
        coordinator.finish(loader, true);
        plants.apply(AgriCore.getPlants(), false);
        events.applyGlobal(true);
        CoreHandler.initPlants();
    }

    private TileEntityCrop placeCrop(BlockPos pos, String plantId, int gain) {
        TileEntityCrop crop = new TileEntityCrop() {
            @Override public void markForUpdate() { }
            @Override public void markDirty() { }
            @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
                this.writeTileNBT(tag);
                return tag;
            }
        };
        crop.setWorld(world);
        crop.setPos(pos);
        world.tiles.put(pos, crop);
        world.blocks.put(pos.down(), Blocks.FARMLAND.getDefaultState());
        world.blocks.put(pos.up(), Blocks.AIR.getDefaultState());
        if (plantId != null) {
            JsonPlant plant = (JsonPlant) AgriApi.getPlantRegistry().get(plantId).orElseThrow(AssertionError::new);
            crop.setSeed(new AgriSeed(plant, new PlantStats(5, gain, 5, true)));
        }
        return crop;
    }

    private TestPlayer player(String name, UUID uuid, double x, double y, double z) {
        return new TestPlayer(world, new GameProfile(uuid, name), x, y, z, false);
    }

    @Test
    void twoCropsOfSameSpeciesHaveIsolatedModifiersAndDoNotMutateSharedDefinition() {
        createPlant("m2:wheat")
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.WHEAT)), 1, 1, 1.0, true).id("main"))
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.GOLD_NUGGET)), 1, 1, 0.0, true).id("hidden"))
                .onInteract(event -> {
                    event.getCrop().getData().setBool("blessed", true);
                    event.getCrop().getModifiers().setProductChance("hidden", "unlock", "SET", 1.0);
                    event.getCrop().getModifiers().setHarvestTrials("extra", "ADD", 1.0);
                    event.getCrop().getTooltips().set("blessed", "Blessed");
                    event.cancel();
                })
                .register();
        commitAll();

        TileEntityCrop cropA = placeCrop(POS_A, "m2:wheat", 1);
        TileEntityCrop cropB = placeCrop(POS_B, "m2:wheat", 1);
        cropA.setGrowthStage(7);
        cropB.setGrowthStage(7);

        // Infuse ONLY cropA
        TestPlayer actor = player("Alice", UUID.fromString("00000000-0000-0000-0000-000000000001"), 10.5, 64.5, 10.5);
        assertTrue(CropScriptHooks.get().onInteract(cropA, actor, EnumHand.MAIN_HAND, ItemStack.EMPTY));

        List<ItemStack> dropsA = new ArrayList<>();
        List<ItemStack> dropsB = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, cropA.onHarvest(dropsA::add, actor));
        assertEquals(MethodResult.SUCCESS, cropB.onHarvest(dropsB::add, actor));

        // cropA has 2 trials (1 base + 1 modifier), each drops wheat + unlocked hidden gold nugget = 4 stacks
        assertEquals(2, countItem(dropsA, Items.WHEAT));
        assertEquals(2, countItem(dropsA, Items.GOLD_NUGGET));
        // cropB untouched: 1 trial, wheat only, 0 gold nuggets
        assertEquals(1, countItem(dropsB, Items.WHEAT));
        assertEquals(0, countItem(dropsB, Items.GOLD_NUGGET));
        // Shared AgriPlant still has chance 0.0 for hidden
        assertEquals(0.0, AgriCore.getPlants().getPlant("m2:wheat").getProducts().getAll().get(1).getChance());
    }

    @Test
    void globalRunsBeforePlantHandlersAndCallbackExceptionRollsBackAtomicallyWithRateLimiting() {
        List<String> order = new ArrayList<>();
        events.submitGlobal(CropEventRegistry.EventKind.HARVEST_PREPARE,
                (com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler) event -> {
                    order.add("global");
                    event.getCrop().getData().setInt("step", 1);
                    event.getModifiers().setHarvestTrials("set_global", "SET", 2.0);
                }, "global.zs:1");

        createPlant("m2:ordered")
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.WHEAT)), 1, 1, 1.0, true).id("main"))
                .onHarvestPrepare(event -> {
                    order.add("plant_1");
                    assertEquals(1, event.getCrop().getData().getInt("step", 0));
                    event.getCrop().getData().setInt("step", 2);
                    event.getModifiers().setHarvestTrials("set_plant", "SET", 3.0);
                })
                .onHarvestPrepare(event -> {
                    order.add("plant_2_boom");
                    event.getCrop().getData().setInt("step", 999);
                    event.getModifiers().setHarvestTrials("bad_override", "SET", 10.0);
                    event.addExtraDrop(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.DIAMOND)));
                    event.setResetStage(5);
                    throw new RuntimeException("Simulated ZenScript crash");
                })
                .onHarvestPrepare(event -> {
                    order.add("plant_3");
                    // Must see plant_1's committed state, NOT plant_2_boom's rolled-back mutations!
                    assertEquals(2, event.getCrop().getData().getInt("step", 0));
                    assertEquals(0, event.getResetStage());
                    assertEquals(0, event.getExtraDrops().length);
                })
                .register();

        // Also test invalid PlantBuilder does NOT register its callbacks
        modifyPlant("m2:ordered")
                .growthChance(5.0) // invalid!
                .onHarvestPrepare(event -> order.add("should_never_run"))
                .register();
        commitAll();

        TileEntityCrop crop = placeCrop(POS_A, "m2:ordered", 1);
        crop.setGrowthStage(7);

        List<ItemStack> drops = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(drops::add, null));
        assertEquals(Arrays.asList("global", "plant_1", "plant_2_boom", "plant_3"), order);
        // plant_1 SET 3.0 beat global SET 2.0; plant_2_boom's SET 10.0 & diamond extra drop were rolled back!
        assertEquals(3, countItem(drops, Items.WHEAT));
        assertEquals(0, countItem(drops, Items.DIAMOND));
        assertEquals(2, crop.snapshotScriptState().getCustomData().getInteger("step"));

        // Repeat 49 more times to verify rate-limiting (total 50 failures -> emitted only at 1, 2, 3, 10, 50 = 5)
        for (int i = 0; i < 49; i++) {
            crop.setGrowthStage(7);
            crop.onHarvest(s -> { }, null);
        }
        assertEquals(50L, events.getErrorLimiter().getTotalReported());
        assertEquals(5L, events.getErrorLimiter().getTotalEmitted());
    }

    @Test
    void harvestPrepareRunsOncePerHarvestAcrossGainTrialsAndSupportsSourcesCancelExtraDropsAndResetStage() {
        AtomicInteger prepareCalls = new AtomicInteger();
        AtomicInteger harvestedCalls = new AtomicInteger();
        List<String> seenSources = new ArrayList<>();
        AtomicReference<Integer> harvestedDropCount = new AtomicReference<>(0);

        createPlant("m2:perennial")
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.WHEAT)), 1, 1, 1.0, true).id("main"))
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.IRON_INGOT)), 1, 1, 0.0, true).id("zero_iron"))
                .onHarvestPrepare(event -> {
                    prepareCalls.incrementAndGet();
                    seenSources.add(event.getSource());
                    event.getModifiers().setProductChance("zero_iron", "activate", "SET", 1.0);
                    event.getModifiers().setProductAmount("main", "double", "MULTIPLY", 2.0);
                    event.addExtraDrop(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.EMERALD, 1)));
                    event.setResetStage(3);
                    if (event.getCrop().getData().getBool("block_harvest", false)) {
                        event.cancel();
                    }
                })
                .onHarvested(event -> {
                    harvestedCalls.incrementAndGet();
                    harvestedDropCount.set(event.getDrops().length);
                })
                .register();
        commitAll();

        // Gain = 10 -> (10 + 3) / 3 = 4 trials! Prepare MUST STILL RUN ONLY ONCE!
        TileEntityCrop crop = placeCrop(POS_A, "m2:perennial", 10);
        crop.setGrowthStage(7);
        TestPlayer realPlayer = player("Bob", UUID.fromString("00000000-0000-0000-0000-000000000002"), 10.5, 64.5, 10.5);

        List<ItemStack> manualDrops = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(manualDrops::add, realPlayer));
        assertEquals(1, prepareCalls.get());
        assertEquals(1, harvestedCalls.get());
        assertEquals("HARVEST", seenSources.get(0));
        assertEquals(8, countItem(manualDrops, Items.WHEAT));       // 4 trials * 2 amount
        assertEquals(4, countItem(manualDrops, Items.IRON_INGOT));  // 4 trials * 1 (0 -> 1.0!)
        assertEquals(1, countItem(manualDrops, Items.EMERALD));     // added ONCE
        assertEquals(3, crop.getGrowthStage());                     // perennial reset stage!
        assertEquals(manualDrops.size(), harvestedDropCount.get().intValue());

        // Automated harvest (null player & FakePlayer) -> AUTOMATED source, identical drops
        crop.setGrowthStage(7);
        List<ItemStack> autoDrops = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(autoDrops::add, null));
        assertEquals("AUTOMATED", seenSources.get(1));
        assertEquals(8, countItem(autoDrops, Items.WHEAT));

        crop.setGrowthStage(7);
        FakePlayer fake = createFakePlayer(world, new GameProfile(UUID.randomUUID(), "[Farmer]"), 10.5, 64.5, 10.5);
        List<ItemStack> fakeDrops = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, crop.onHarvest(fakeDrops::add, fake));
        assertEquals("AUTOMATED", seenSources.get(2));
        assertEquals(8, countItem(fakeDrops, Items.WHEAT));

        // Cancel on HARVEST prevents harvest AND keeps stage mature
        crop.setGrowthStage(7);
        CropInstanceState blocked = crop.snapshotScriptState();
        blocked.getCustomData().setBoolean("block_harvest", true);
        crop.commitScriptState(blocked);
        List<ItemStack> canceledDrops = new ArrayList<>();
        assertEquals(MethodResult.FAIL, crop.onHarvest(canceledDrops::add, realPlayer));
        assertTrue(canceledDrops.isEmpty());
        assertEquals(7, crop.getGrowthStage());

        // Cancel on BREAK suppresses mature products ONLY, still breaks crop & drops sticks/seed
        List<ItemStack> brokenDrops = new ArrayList<>();
        assertEquals(MethodResult.SUCCESS, crop.onBroken(brokenDrops::add, realPlayer));
        assertEquals("BREAK", seenSources.get(4));
        assertEquals(0, countItem(brokenDrops, Items.WHEAT));
        assertEquals(0, countItem(brokenDrops, Items.EMERALD));
        assertEquals(1, countItem(brokenDrops, AgriItems.getInstance().CROPS));

        // Rake on non-cancelled mature crop -> RAKE source with identical product rules
        TileEntityCrop cropRake = placeCrop(POS_B, "m2:perennial", 10);
        cropRake.setGrowthStage(7);
        List<ItemStack> rakeDrops = new ArrayList<>();
        assertTrue(cropRake.onRaked(rakeDrops::add, realPlayer));
        assertEquals("RAKE", seenSources.get(5));
        assertFalse(cropRake.hasSeed());
    }

    @Test
    void contextExposesCoordinatesReadOnlyTileNbtEnvironmentAndFilteredNearbyPlayers() throws Throwable {
        AtomicReference<Boolean> checked = new AtomicReference<>(false);
        AtomicReference<Throwable> callbackFailure = new AtomicReference<>();
        createPlant("m2:sensor")
                .product(Plants.product(CraftTweakerAdapters.toIItemStack(new ItemStack(Items.WHEAT)), 1, 1, 1.0, true))
                .onHarvestPrepare(event -> {
                    try {
                        assertEquals(10, event.getCrop().getX());
                        assertEquals(64, event.getCrop().getY());
                        assertEquals(10, event.getCrop().getZ());
                        assertEquals(10, event.getCrop().getPos().getX());
                        assertEquals(0, event.getCrop().getDimension());
                        assertEquals("m2:sensor", event.getCrop().getPlantId());
                        assertEquals(13, event.getCrop().getLight());
                        assertEquals(11, event.getCrop().getSkyLight());
                        assertEquals(7, event.getCrop().getBlockLight());
                        assertTrue(event.getCrop().isRaining());
                        assertTrue(event.getCrop().isThundering());
                        assertTrue(event.getCrop().canSeeSky());
                        assertEquals(26000L, event.getCrop().getWorldTime());
                        assertEquals(2000L, event.getCrop().getDayTime());
                        assertTrue(event.getCrop().isDaytime());
                        assertEquals(9, event.getCrop().getRedstonePower());
                        assertEquals("minecraft:plains", event.getCrop().getBiomeId());
                        assertEquals("farmland_soil", event.getCrop().getSoilId());
                        assertEquals(2, event.getCrop().countBlocks(CraftTweakerAdapters.toIItemStack(new ItemStack(Blocks.IRON_BLOCK)), -1, -2, -1, 1, -2, 1));

                        // TileEntity NBT is read-only snapshot containing native fields & custom data
                        event.getCrop().getData().setInt("tag_val", 77);
                        assertEquals("m2:sensor", event.getCrop().getTileNbt().memberGet("agri_seed").asString());
                        assertEquals(77, event.getCrop().getTileNbt().memberGet(CropInstanceState.NBT_CUSTOM_DATA)
                                .memberGet("tag_val").asInt());
                        assertThrows(UnsupportedOperationException.class,
                                () -> event.getCrop().getTileNbt().memberSet("agri_seed", new DataInt(1)));

                        // Nearby players: exclude dead, spectator, and FakePlayer by default; tie-break by UUID!
                        CropPlayerView[] realOnly = event.getCrop().nearbyPlayers(20.0);
                        assertEquals(2, realOnly.length);
                        assertEquals("TieA", realOnly[0].getName());
                        assertEquals("TieB", realOnly[1].getName());
                        assertFalse(realOnly[0].isFake());
                        assertEquals(42, realOnly[0].getForgeData().memberGet("aura").asInt());
                        assertEquals(42, realOnly[0].getNbt().memberGet("ForgeData").memberGet("aura").asInt());

                        // Including fake players picks closer FakePlayer first!
                        CropPlayerView nearestWithFake = event.getCrop().nearestPlayer(20.0, true);
                        assertNotNull(nearestWithFake);
                        assertTrue(nearestWithFake.isFake());

                        // Empty radius returns null / empty array cleanly
                        assertNull(event.getCrop().nearestPlayer(0.1));
                        assertEquals(0, event.getCrop().nearbyPlayers(0.1).length);
                        checked.set(true);
                    } catch (Throwable t) {
                        callbackFailure.set(t);
                        throw t;
                    }
                })
                .register();
        commitAll();

        world.light = 13;
        world.skyLight = 11;
        world.blockLight = 7;
        world.raining = true;
        world.thundering = true;
        world.canSeeSky = true;
        world.worldTime = 26000L;
        world.daytime = true;
        world.redstone = 9;
        world.biome = Biomes.PLAINS;
        world.blocks.put(POS_A.add(0, -2, 0), Blocks.IRON_BLOCK.getDefaultState());
        world.blocks.put(POS_A.add(1, -2, 0), Blocks.IRON_BLOCK.getDefaultState());

        TestPlayer tieB = player("TieB", UUID.fromString("00000000-0000-0000-0000-00000000000b"), 14.5, 64.5, 10.5);
        TestPlayer tieA = player("TieA", UUID.fromString("00000000-0000-0000-0000-00000000000a"), 6.5, 64.5, 10.5);
        tieA.getEntityData().setInteger("aura", 42);
        TestPlayer spectator = new TestPlayer(world, new GameProfile(UUID.randomUUID(), "Spec"), 10.5, 64.5, 10.5, true);
        TestPlayer dead = player("Dead", UUID.randomUUID(), 10.5, 64.5, 10.5);
        dead.isDead = true;
        FakePlayer fake = createFakePlayer(world, new GameProfile(UUID.randomUUID(), "[Auto]"), 11.5, 64.5, 10.5);

        world.playerEntities.addAll(Arrays.asList(tieB, spectator, dead, fake, tieA));

        TileEntityCrop crop = placeCrop(POS_A, "m2:sensor", 1);
        crop.setGrowthStage(7);
        crop.onHarvest(s -> { }, null);
        if (callbackFailure.get() != null) {
            throw callbackFailure.get();
        }
        assertTrue(checked.get());
    }

    @Test
    void onInteractInterceptsBeforeAgriToolsAndConsumesHeldItem() {
        AtomicInteger interactCount = new AtomicInteger();
        createPlant("m2:guarded")
                .onInteract(event -> {
                    interactCount.incrementAndGet();
                    event.consumeHeldItem(1);
                    event.cancel();
                })
                .register();
        commitAll();

        TileEntityCrop crop = placeCrop(POS_A, "m2:guarded", 1);
        crop.setGrowthStage(7);
        // Holding a Rake (an ITEM_EXCLUDE tool!) - onInteract intercepts and consumes item cleanly
        TestPlayer actor = player("ToolUser", UUID.randomUUID(), 10.5, 64.5, 10.5);
        ItemStack rakeStack = new ItemStack(AgriItems.getInstance().HAND_RAKE, 2);
        actor.setHeldItem(EnumHand.MAIN_HAND, rakeStack);

        boolean intercepted = CropScriptHooks.get().onInteract(crop, actor, EnumHand.MAIN_HAND, rakeStack);
        assertTrue(intercepted);
        assertEquals(1, interactCount.get());
        assertEquals(1, rakeStack.getCount()); // consumed 1 in survival!
        assertEquals(7, crop.getGrowthStage()); // harvest was blocked!
    }

    @Test
    void fertilizeAndGrowthCheckSupportAllowOverrideSkipGrowthStepAndFertileOverride() {
        List<String> sources = new ArrayList<>();
        List<CropGrownEvent> grown = new ArrayList<>();
        createPlant("m2:mystic")
                .bonemeal(false)
                .minLight(15).maxLight(16)
                .growthChance(0.0).growthBonus(0.0)
                .onFertilize(event -> {
                    event.setAllowed(true); // override bonemeal(false)!
                    event.setConsumeItem(false); // keep bonemeal!
                    if (event.getCrop().getData().getBool("buff_only", false)) {
                        event.getCrop().getData().setBool("buffed", true);
                        event.setSkipDefaultGrowth(true);
                    }
                })
                .onGrowthCheck(event -> {
                    sources.add(event.getSource());
                    assertFalse(event.isBaseFertile()); // light is only 5, fails minLight 15
                    event.setFertile(true);             // override fertility!
                    event.getModifiers().setGrowthChance("guaranteed", "SET", 1.0);
                    event.setGrowthStep(3);
                })
                .onGrown(grown::add)
                .register();
        commitAll();

        world.light = 5;
        TileEntityCrop crop = placeCrop(POS_A, "m2:mystic", 1);
        TestPlayer actor = player("Mage", UUID.randomUUID(), 10.5, 64.5, 10.5);
        ItemStack bonemeal = new ItemStack(Items.DYE, 3, 15);

        // Apply bonemeal -> overrides bonemeal(false), doesn't consume item, grows +3 stages via onGrowthCheck(FERTILIZER)!
        assertTrue(BonemealWrapper.INSTANCE.applyFertilizer(actor, world, POS_A, crop, bonemeal, new Random(1L)));
        assertEquals(3, bonemeal.getCount()); // consumeItem=false worked!
        assertEquals(3, crop.getGrowthStage());
        assertEquals(Collections.singletonList("FERTILIZER"), sources);

        // Natural growth tick -> grows another +3 stages to 6 via NATURAL
        assertEquals(MethodResult.SUCCESS, crop.onGrowthTick(CropGrowthSource.NATURAL, null));
        assertEquals(6, crop.getGrowthStage());
        assertEquals(Arrays.asList("FERTILIZER", "NATURAL"), sources);

        // Fertilize with skipDefaultGrowth -> applies custom buff without growing further
        CropInstanceState st = crop.snapshotScriptState();
        st.getCustomData().setBoolean("buff_only", true);
        crop.commitScriptState(st);
        assertTrue(BonemealWrapper.INSTANCE.applyFertilizer(actor, world, POS_A, crop, bonemeal, new Random(1L)));
        assertEquals(6, crop.getGrowthStage());
        assertTrue(crop.snapshotScriptState().getCustomData().getBoolean("buffed"));
        assertEquals(2, grown.size());
        assertGrown(grown.get(0), "FERTILIZER", actor, 0, 3, false, 3);
        assertGrown(grown.get(1), "NATURAL", null, 3, 6, false, 6);
    }

    @Test
    void grownReportsFastPathSourcesAndDynamicMaturityIncludingDirectGrowthTicks() {
        List<CropGrownEvent> grown = new ArrayList<>();
        createPlant("m2:fast_grown").growthChance(1.0).growthBonus(0.0).growthStages(8)
                .onGrown(grown::add).register();
        commitAll();
        assertFalse(events.hasAnyGrowthListeners());
        assertTrue(events.hasAnyGrownListeners());

        TileEntityCrop crop = placeCrop(POS_A, "m2:fast_grown", 1);
        CropInstanceState state = crop.snapshotScriptState();
        CropContext context = new CropContext(crop, null, state);
        context.getModifiers().setGrowthStages("shorter", "SET", 4);
        crop.commitScriptStateAndStage(state, context.getStage());
        assertEquals(4, crop.getEffectiveGrowthStages());

        crop.applyGrowthTick();
        int firstFrame = crop.getMappedRenderStage();
        assertEquals(MethodResult.SUCCESS, crop.onGrowthTick());
        int secondFrame = crop.getMappedRenderStage();
        TestPlayer actor = player("Grower", UUID.randomUUID(), 10.5, 64.5, 10.5);
        assertTrue(BonemealWrapper.INSTANCE.applyFertilizer(actor, world, POS_A, crop,
                new ItemStack(Items.DYE, 1, 15), new Random(1L)));
        assertTrue(crop.isMature());
        crop.applyGrowthTick();
        crop.onGrowthTick();

        assertEquals(3, grown.size());
        assertGrown(grown.get(0), "NATURAL", null, 0, 1, false, firstFrame);
        assertGrown(grown.get(1), "NATURAL", null, 1, 2, false, secondFrame);
        assertGrown(grown.get(2), "FERTILIZER", actor, 2, 3, true, crop.getTextureCount() - 1);
        assertEquals(4, grown.get(2).getCrop().getGrowthStages());
    }

    private static void assertGrown(CropGrownEvent event, String source, EntityPlayer player,
                                    int fromStage, int toStage, boolean becameMature, int renderStage) {
        assertEquals(source, event.getSource());
        if (player == null) {
            assertNull(event.getPlayer());
        } else {
            assertEquals(player.getName(), event.getPlayer().getName());
            assertSame(player, event.getPlayer().getInternal());
        }
        assertEquals(fromStage, event.getFromStage());
        assertEquals(toStage, event.getToStage());
        assertEquals(toStage - fromStage, event.getDelta());
        assertEquals(becameMature, event.isBecameMature());
        assertEquals(toStage, event.getCrop().getStage());
        assertEquals(becameMature, event.getCrop().isMature());
        assertEquals(renderStage, event.getCrop().getRenderStage());
    }

    @Test
    void grownCommitsInOrderAndRollsBackFailedEditsWithoutUndoingGrowth() {
        List<String> order = new ArrayList<>();
        List<Integer> seenStages = new ArrayList<>();
        createPlant("m2:grown_edits").growthChance(1.0).growthBonus(0.0)
                .onGrown(event -> {
                    order.add("edit");
                    CropContext context = event.getCrop();
                    seenStages.add(context.getStage());
                    context.setStage(3);
                    context.setRenderStage(2);
                    context.getTooltips().set("grown", "Growth recorded");
                    context.getModifiers().setHarvestTrials("bonus", "ADD", 1.0);
                })
                .onGrown(event -> {
                    order.add("observe");
                    seenStages.add(event.getCrop().getStage());
                    event.getCrop().getData().setInt("transition", event.getToStage());
                }).register();
        events.submitGlobal(CropEventRegistry.EventKind.GROWN, (CropGrownHandler) event -> {
            order.add("fail");
            CropContext context = event.getCrop();
            context.setStage(0);
            context.setRenderStage(4);
            context.getTooltips().set("bad", "Discard me");
            context.getData().setInt("bad", 1);
            context.getModifiers().setGrowthChance("bad", "SET", 0.0);
            throw new IllegalStateException("Reject grown edits");
        }, "grown.zs:1");
        commitAll();

        TileEntityCrop crop = placeCrop(POS_A, "m2:grown_edits", 1);
        assertEquals(MethodResult.SUCCESS, crop.onGrowthTick());
        assertEquals(Arrays.asList("fail", "edit", "observe"), order);
        assertEquals(Arrays.asList(1, 3), seenStages);
        assertEquals(3, crop.getGrowthStage());
        assertEquals(2, crop.getMappedRenderStage());
        CropInstanceState state = crop.snapshotScriptState();
        assertEquals(Collections.singletonMap("grown", "Growth recorded"), state.getTooltips());
        assertEquals(1, state.getCustomData().getInteger("transition"));
        assertFalse(state.getCustomData().hasKey("bad"));
        assertTrue(state.getModifiers().hasAnyForTarget(CropModifierTarget.HARVEST_TRIALS));
        assertFalse(state.getModifiers().hasAnyForTarget(CropModifierTarget.GROWTH_CHANCE));
        assertEquals(1, events.getErrorLimiter().getTotalReported());
    }

    @Test
    void grownDoesNotFireForCanceledOrFailedGrowth() {
        List<CropGrownEvent> grown = new ArrayList<>();
        createPlant("m2:canceled_growth").growthChance(1.0).growthBonus(0.0)
                .onGrowthCheck(event -> event.cancel()).onGrown(grown::add).register();
        createPlant("m2:failed_growth_roll").growthChance(0.0).growthBonus(0.0)
                .onGrown(grown::add).register();
        commitAll();

        TileEntityCrop canceled = placeCrop(POS_A, "m2:canceled_growth", 1);
        TileEntityCrop failedRoll = placeCrop(POS_B, "m2:failed_growth_roll", 1);
        assertEquals(MethodResult.FAIL, canceled.onGrowthTick());
        assertEquals(MethodResult.FAIL, failedRoll.onGrowthTick());
        assertEquals(0, canceled.getGrowthStage());
        assertEquals(0, failedRoll.getGrowthStage());
        assertTrue(grown.isEmpty());
    }

    @Test
    void lifecycleChunkUnloadTrowelPreservationAndSeedStackability() {
        List<String> removeReasons = new ArrayList<>();
        List<String> plantSources = new ArrayList<>();
        AtomicReference<Integer> plantedSeedTag = new AtomicReference<>(-1);

        createPlant("m2:default_trowel")
                .onRemove(event -> removeReasons.add(event.getReason()))
                .onPlant(event -> plantSources.add(event.getSource()))
                .register();

        createPlant("m2:keep_trowel")
                .keepDataOnTrowel(true)
                .onPlant(event -> {
                    plantSources.add(event.getSource());
                    if (event.getSeedItem() != null && event.getSeedItem().hasTag()
                            && event.getSeedItem().getTag().memberGet("lineage") != null) {
                        plantedSeedTag.set(event.getSeedItem().getTag().memberGet("lineage").asInt());
                    }
                })
                .onRemove(event -> {
                    removeReasons.add(event.getReason());
                    if (event.getCrop().getData().getBool("pass_lineage", false)) {
                        event.setSeedDropTag("lineage", new DataInt(99));
                    }
                })
                .register();
        commitAll();

        // 1. Chunk unload MUST NOT fire onRemove and MUST preserve state
        TileEntityCrop unloadCrop = placeCrop(POS_A, "m2:default_trowel", 1);
        CropInstanceState state = unloadCrop.snapshotScriptState();
        state.getCustomData().setInteger("keep", 7);
        unloadCrop.commitScriptState(state);
        unloadCrop.onChunkUnload();
        assertTrue(removeReasons.isEmpty());
        assertEquals(7, unloadCrop.snapshotScriptState().getCustomData().getInteger("keep"));

        // 2. Default Trowel DOES NOT preserve customData
        ItemTrowel trowel = (ItemTrowel) AgriItems.getInstance().TROWEL;
        TestPlayer actor = player("Gardener", UUID.randomUUID(), 10.5, 64.5, 10.5);
        ItemStack trowelStack = new ItemStack(trowel);
        actor.setHeldItem(EnumHand.MAIN_HAND, trowelStack);

        assertEquals(EnumActionResult.SUCCESS, trowel.onItemUse(actor, world, POS_A, EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0));
        assertFalse(unloadCrop.hasSeed());
        assertEquals(Collections.singletonList("TROWEL"), removeReasons);

        TileEntityCrop destA = placeCrop(POS_B, null, 1);
        assertEquals(EnumActionResult.SUCCESS, trowel.onItemUse(actor, world, POS_B, EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0));
        assertTrue(destA.hasSeed());
        assertFalse(destA.hasScriptState()); // NOT preserved by default!
        assertEquals(Collections.singletonList("TROWEL"), plantSources);

        // 3. Plant with keepDataOnTrowel(true) DOES preserve customData & tooltips and clears trowel NBT on replant
        TileEntityCrop srcKeep = placeCrop(POS_A, "m2:keep_trowel", 1);
        CropInstanceState keepState = srcKeep.snapshotScriptState();
        keepState.getCustomData().setString("soul", "phoenix");
        keepState.setTooltip("soul", "Phoenix");
        srcKeep.commitScriptState(keepState);

        ItemStack trowel2 = new ItemStack(trowel);
        actor.setHeldItem(EnumHand.MAIN_HAND, trowel2);
        assertEquals(EnumActionResult.SUCCESS, trowel.onItemUse(actor, world, POS_A, EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0));
        assertTrue(trowel2.getTagCompound().hasKey(CropInstanceState.NBT_TROWEL_STATE));

        TileEntityCrop destKeep = placeCrop(POS_B, null, 1);
        assertEquals(EnumActionResult.SUCCESS, trowel.onItemUse(actor, world, POS_B, EnumHand.MAIN_HAND, EnumFacing.UP, 0, 0, 0));
        assertEquals("phoenix", destKeep.snapshotScriptState().getCustomData().getString("soul"));
        assertEquals("Phoenix", destKeep.snapshotScriptState().getTooltips().get("soul"));
        assertFalse(trowel2.getTagCompound().hasKey(CropInstanceState.NBT_TROWEL_STATE));

        // 4. Seed stackability: two broken crops with DIFFERENT customData drop stackable seeds with identical NBT!
        TileEntityCrop s1 = placeCrop(POS_A, "m2:keep_trowel", 1);
        CropInstanceState d1 = s1.snapshotScriptState();
        d1.getCustomData().setInteger("unique", 1);
        s1.commitScriptState(d1);

        TileEntityCrop s2 = placeCrop(POS_B, "m2:keep_trowel", 1);
        CropInstanceState d2 = s2.snapshotScriptState();
        d2.getCustomData().setInteger("unique", 2);
        s2.commitScriptState(d2);

        List<ItemStack> drops1 = new ArrayList<>();
        List<ItemStack> drops2 = new ArrayList<>();
        s1.onBroken(drops1::add, null, CropRemoveReason.SOIL_LOST);
        s2.onBroken(drops2::add, null, CropRemoveReason.BREAK);
        ItemStack seed1 = findSeed(drops1);
        ItemStack seed2 = findSeed(drops2);
        assertNotNull(seed1);
        assertNotNull(seed2);
        assertTrue(ItemStack.areItemsEqual(seed1, seed2));
        assertTrue(ItemStack.areItemStackTagsEqual(seed1, seed2)); // 100% stackable!
        assertTrue(removeReasons.contains("SOIL_LOST"));

        // 5. Explicit seed NBT inheritance on onRemove -> read back on onPlant
        TileEntityCrop s3 = placeCrop(POS_A, "m2:keep_trowel", 1);
        CropInstanceState d3 = s3.snapshotScriptState();
        d3.getCustomData().setBoolean("pass_lineage", true);
        s3.commitScriptState(d3);
        List<ItemStack> drops3 = new ArrayList<>();
        s3.onBroken(drops3::add, null);
        ItemStack lineageSeed = findSeed(drops3);
        assertNotNull(lineageSeed);
        assertEquals(99, lineageSeed.getTagCompound().getInteger("lineage"));

        TileEntityCrop replanted = placeCrop(POS_B, null, 1);
        AgriSeed parsed = AgriApi.getSeedRegistry().valueOf(lineageSeed).orElseThrow(AssertionError::new);
        assertEquals(MethodResult.SUCCESS, replanted.onApplySeeds(parsed, actor, lineageSeed));
        assertEquals(99, plantedSeedTag.get().intValue());
    }

    private static int countItem(List<ItemStack> stacks, net.minecraft.item.Item item) {
        int total = 0;
        for (ItemStack stack : stacks) {
            if (stack.getItem() == item) total += stack.getCount();
        }
        return total;
    }

    private static ItemStack findSeed(List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            if (stack.getItem() == AgriItems.getInstance().AGRI_SEED) return stack;
        }
        return null;
    }

    private static class TestWorld extends World {
        final Map<BlockPos, IBlockState> blocks = new HashMap<>();
        final Map<BlockPos, TileEntity> tiles = new HashMap<>();
        int light = 15;
        int skyLight = 15;
        int blockLight = 0;
        boolean raining = false;
        boolean thundering = false;
        boolean canSeeSky = true;
        long worldTime = 1000L;
        boolean daytime = true;
        int redstone = 0;
        Biome biome = Biomes.PLAINS;

        TestWorld() {
            super(null, null, new WorldProviderSurface(), new Profiler(), false);
        }

        @Override public IBlockState getBlockState(BlockPos pos) {
            return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }
        @Override public TileEntity getTileEntity(BlockPos pos) { return tiles.get(pos); }
        @Override public void removeTileEntity(BlockPos pos) { tiles.remove(pos); }
        @Override public boolean setBlockToAir(BlockPos pos) { blocks.put(pos, Blocks.AIR.getDefaultState()); return true; }
        @Override public int getLightFromNeighbors(BlockPos pos) { return light; }
        @Override public int getLightFor(EnumSkyBlock type, BlockPos pos) { return type == EnumSkyBlock.SKY ? skyLight : blockLight; }
        @Override public boolean isRaining() { return raining; }
        @Override public boolean isThundering() { return thundering; }
        @Override public boolean canSeeSky(BlockPos pos) { return canSeeSky; }
        @Override public long getWorldTime() { return worldTime; }
        @Override public boolean isDaytime() { return daytime; }
        @Override public int getRedstonePowerFromNeighbors(BlockPos pos) { return redstone; }
        @Override public Biome getBiome(BlockPos pos) { return biome; }
        @Override public void playEvent(int type, BlockPos pos, int data) { }
        @Override public BlockPos getSpawnPoint() { return BlockPos.ORIGIN; }
        @Override protected IChunkProvider createChunkProvider() { throw new UnsupportedOperationException(); }
        @Override protected boolean isChunkLoaded(int chunkX, int chunkZ, boolean allowEmpty) { return true; }
    }

    private static class TestPlayer extends EntityPlayer {
        private final boolean spectator;

        TestPlayer(World world, GameProfile profile, double x, double y, double z, boolean spectator) {
            super(world, profile);
            this.spectator = spectator;
            this.setPosition(x, y, z);
        }

        @Override public boolean isSpectator() { return spectator; }
        @Override public boolean isCreative() { return false; }
        @Override public void writeEntityToNBT(NBTTagCompound compound) { }
    }

    private static class StubFakePlayer extends FakePlayer {
        StubFakePlayer() {
            super(null, null);
        }

        @Override public boolean isEntityAlive() { return !this.isDead; }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return false; }
    }

    private static FakePlayer createFakePlayer(World world, GameProfile profile, double x, double y, double z) {
        try {
            java.lang.reflect.Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
            FakePlayer fake = (FakePlayer) unsafe.allocateInstance(StubFakePlayer.class);
            fake.world = world;
            fake.posX = x;
            fake.posY = y;
            fake.posZ = z;
            fake.isDead = false;
            setField(net.minecraft.entity.Entity.class, fake, "entityUniqueID", profile.getId());
            setField(net.minecraft.entity.Entity.class, fake, "cachedUniqueIdString", profile.getId().toString());
            setField(EntityPlayer.class, fake, "gameProfile", profile);
            return fake;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void setField(Class<?> owner, Object instance, String name, Object value) throws Exception {
        java.lang.reflect.Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }
}
