package com.infinityraider.agricraft.farming.cropstate;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriRequirement;
import com.agricraft.agricore.plant.AgriStack;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CropModifierAndStateTest {

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @BeforeEach
    void setUp() {
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
        AgriApi.getStatRegistry().registerAdapter(new PlantStats());
        CropScriptHooks.reset();
    }

    @AfterEach
    void tearDown() {
        CropScriptHooks.reset();
        AgriApi.getPlantRegistry().get("test:state_plant").ifPresent(AgriApi.getPlantRegistry()::remove);
    }

    @Test
    void pipelineFollowsSetAddMultiplyClampAndPriorityTieBreaking() {
        CropModifierStore persistent = new CropModifierStore();
        CropModifierStore temp = new CropModifierStore();

        // base = 0.2 -> SET persistent 0.4 -> ADD +0.1 -> MULTIPLY *1.5 = (0.4 + 0.1) * 1.5 = 0.75
        persistent.put(CropModifierTarget.GROWTH_CHANCE, "", "p_set", CropModifierOp.SET, 0.4, 0);
        persistent.put(CropModifierTarget.GROWTH_CHANCE, "", "p_add", CropModifierOp.ADD, 0.1, 0);
        temp.put(CropModifierTarget.GROWTH_CHANCE, "", "t_mul", CropModifierOp.MULTIPLY, 1.5, 0);
        assertEquals(0.75, CropModifierPipeline.evaluateChance(0.2, CropModifierTarget.GROWTH_CHANCE, persistent, temp), 1e-9);

        // Temporary SET beats persistent SET at same priority
        temp.put(CropModifierTarget.GROWTH_CHANCE, "", "t_set", CropModifierOp.SET, 0.2, 0);
        assertEquals(0.45, CropModifierPipeline.evaluateChance(0.2, CropModifierTarget.GROWTH_CHANCE, persistent, temp), 1e-9);

        // Higher priority persistent SET beats lower priority temporary SET
        persistent.put(CropModifierTarget.GROWTH_CHANCE, "", "p_high", CropModifierOp.SET, 0.6, 10);
        assertEquals(1.0, CropModifierPipeline.evaluateChance(0.2, CropModifierTarget.GROWTH_CHANCE, persistent, temp), 1e-9); // (0.6+0.1)*1.5=1.05 -> clamped 1.0

        // Named modifier replacement replaces instead of stacking
        persistent.put(CropModifierTarget.GROWTH_CHANCE, "", "p_add", CropModifierOp.ADD, -0.5, 0);
        assertEquals(0.15, CropModifierPipeline.evaluateChance(0.2, CropModifierTarget.GROWTH_CHANCE, persistent, temp), 1e-9); // (0.6-0.5)*1.5=0.15

        // Removing modifier restores prior behavior
        assertTrue(persistent.remove(CropModifierTarget.GROWTH_CHANCE, "", "p_high"));
        assertFalse(persistent.remove(CropModifierTarget.GROWTH_CHANCE, "", "p_high"));
        assertEquals(0.0, CropModifierPipeline.evaluateChance(0.2, CropModifierTarget.GROWTH_CHANCE, persistent, temp), 1e-9); // (0.2-0.5)*1.5=-0.45 -> clamped 0.0
    }

    @Test
    void productModifiersCombineByIndexAndIdAndClampTrialsAndAmounts() {
        CropModifierStore persistent = new CropModifierStore();
        CropModifierStore temp = new CropModifierStore();

        persistent.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(0),
                "from_idx", CropModifierOp.SET, 0.25, 0);
        temp.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier("bonus_iron"),
                "from_id", CropModifierOp.ADD, 0.5, 0);
        assertEquals(0.75, CropModifierPipeline.evaluateProductChance(0.0, "bonus_iron", 0, persistent, temp), 1e-9);
        assertEquals(0.25, CropModifierPipeline.evaluateProductChance(0.0, "other", 0, persistent, temp), 1e-9);

        persistent.put(CropModifierTarget.HARVEST_TRIALS, "", "plus_two", CropModifierOp.ADD, 2.0, 0);
        temp.put(CropModifierTarget.HARVEST_TRIALS, "", "mul", CropModifierOp.MULTIPLY, 1.5, 0);
        assertEquals(4, CropModifierPipeline.evaluateHarvestTrials(1, persistent, temp)); // (1+2)*1.5 = 4.5 -> floor 4

        temp.put(CropModifierTarget.HARVEST_TRIALS, "", "huge", CropModifierOp.ADD, 500.0, 0);
        assertEquals(CropModifierPipeline.MAX_HARVEST_TRIALS, CropModifierPipeline.evaluateHarvestTrials(1, persistent, temp));

        persistent.put(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier("bonus_iron"),
                "double", CropModifierOp.MULTIPLY, 2.0, 0);
        assertEquals(6, CropModifierPipeline.evaluateProductAmount(3, "bonus_iron", 0, persistent, temp));
    }

    @Test
    void invalidModifierInputsAreRejected() {
        CropModifierStore store = new CropModifierStore();
        assertThrows(IllegalArgumentException.class, () -> CropModifierOp.parse("BAD"));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.GROWTH_CHANCE, "", "", CropModifierOp.ADD, 0.1, 0));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.GROWTH_CHANCE, "", "nan", CropModifierOp.ADD, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.GROWTH_CHANCE, "", "inf", CropModifierOp.ADD, Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.PRODUCT_CHANCE, "", "over", CropModifierOp.SET, 1.2, 0));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.PRODUCT_CHANCE, "", "neg", CropModifierOp.SET, -0.1, 0));
        assertThrows(IllegalArgumentException.class, () -> store.put(CropModifierTarget.HARVEST_TRIALS, "", "neg", CropModifierOp.SET, -1.0, 0));
    }

    @Test
    void tileSaveNbtPersistsAllStateWhileClientUpdateTagSyncsOnlyTooltips() {
        AgriPlant raw = new AgriPlant("test:state_plant", "State Plant", "State Seeds",
                Collections.emptyList(), new com.agricraft.agricore.lang.AgriString(""),
                true, 1, 0.5, 0.025, false, false, 0.1, 0.0, 0.0, 1.0, 0.0,
                new AgriProductList(Collections.singletonList(
                        new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 1, 1.0, true, "main"))),
                new AgriRequirement(Collections.singletonList("farmland_soil"), Collections.emptyList(), 0, 16),
                new com.agricraft.agricore.plant.AgriTexture(), "test/state_plant.json", true);
        JsonPlant plant = new JsonPlant(raw);
        AgriApi.getPlantRegistry().add(plant);

        final int[] updateCalls = {0};
        final int[] dirtyCalls = {0};
        TileEntityCrop serverCrop = new TileEntityCrop() {
            @Override public void markForUpdate() { updateCalls[0]++; }
            @Override public void markDirty() { dirtyCalls[0]++; }
            @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
                this.writeTileNBT(tag);
                return tag;
            }
        };
        serverCrop.setSeed(new AgriSeed(plant, new PlantStats(5, 6, 7, true)));

        // Mutate server-only customData and modifiers -> should markDirty only, NOT markForUpdate!
        CropInstanceState state = serverCrop.snapshotScriptState();
        state.getCustomData().setInteger("infusion", 3);
        state.getModifiers().put(CropModifierTarget.GROWTH_CHANCE, "", "boost", CropModifierOp.MULTIPLY, 1.5, 0);
        int updatesBeforeDataOnly = updateCalls[0];
        serverCrop.commitScriptState(state);
        assertEquals(updatesBeforeDataOnly, updateCalls[0]);
        assertTrue(dirtyCalls[0] > 0);

        // Now add tooltip -> MUST trigger markForUpdate!
        state.setTooltip("star", "Star Infused");
        serverCrop.commitScriptState(state);
        assertEquals(updatesBeforeDataOnly + 1, updateCalls[0]);

        // Verify full disk save contains everything
        NBTTagCompound saveTag = new NBTTagCompound();
        serverCrop.writeToNBT(saveTag);
        assertTrue(saveTag.hasKey(CropInstanceState.NBT_CUSTOM_DATA));
        assertTrue(saveTag.hasKey(CropInstanceState.NBT_MODIFIERS));
        assertTrue(saveTag.hasKey(CropInstanceState.NBT_TOOLTIPS));

        TileEntityCrop reloadedServer = new TileEntityCrop() {
            @Override public void markForUpdate() { }
            @Override public void markDirty() { }
        };
        reloadedServer.readFromNBT(saveTag);
        assertEquals(3, reloadedServer.snapshotScriptState().getCustomData().getInteger("infusion"));
        assertTrue(reloadedServer.snapshotScriptState().getModifiers().has(CropModifierTarget.GROWTH_CHANCE, "", "boost"));
        assertEquals("Star Infused", reloadedServer.snapshotScriptState().getTooltips().get("star"));

        // Verify lean client sync tag contains tooltips ONLY, NOT customData or modifiers
        NBTTagCompound syncTag = serverCrop.getUpdateTag();
        assertFalse(syncTag.hasKey(CropInstanceState.NBT_CUSTOM_DATA));
        assertFalse(syncTag.hasKey(CropInstanceState.NBT_MODIFIERS));
        assertTrue(syncTag.hasKey(CropInstanceState.NBT_TOOLTIPS));

        TileEntityCrop clientCrop = new TileEntityCrop() {
            @Override public void markForUpdate() { }
            @Override public void markDirty() { }
            @Override public java.util.Optional<com.infinityraider.agricraft.api.v1.soil.IAgriSoil> getSoil() {
                return java.util.Optional.empty();
            }
            @Override public boolean isFertile(com.infinityraider.agricraft.api.v1.plant.IAgriPlant p) { return true; }
        };
        clientCrop.readFromNBT(syncTag);
        assertTrue(clientCrop.snapshotScriptState().getCustomData().isEmpty());
        assertTrue(clientCrop.snapshotScriptState().getModifiers().isEmpty());
        assertEquals("Star Infused", clientCrop.snapshotScriptState().getTooltips().get("star"));

        List<String> displayLines = new ArrayList<>();
        clientCrop.addDisplayInfo(displayLines::add);
        assertTrue(displayLines.contains("Star Infused"));

        // Verify legacy save without zen tags loads cleanly with null state
        NBTTagCompound legacyTag = saveTag.copy();
        legacyTag.removeTag(CropInstanceState.NBT_CUSTOM_DATA);
        legacyTag.removeTag(CropInstanceState.NBT_MODIFIERS);
        legacyTag.removeTag(CropInstanceState.NBT_TOOLTIPS);
        reloadedServer.readFromNBT(legacyTag);
        assertFalse(reloadedServer.hasScriptState());
    }
}
