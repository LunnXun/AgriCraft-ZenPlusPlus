package com.infinityraider.agricraft.compat.computer.methods;

import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import java.lang.reflect.Proxy;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MethodGetGrowthStageTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void emptyCropHasZeroProgress() {
        assertEquals(0.0, progress(null, 0));
    }

    @Test
    void singleStagePlantIsAlreadyMature() {
        assertEquals(100.0, progress(seed(1), 0));
    }

    @Test
    void usesTileStageAndPlantStageCountWithoutRequiringAWorld() {
        for (int stages : new int[]{2, 8, 16}) {
            AgriSeed seed = seed(stages);
            assertEquals(0.0, progress(seed, 0));
            assertEquals(100.0, progress(seed, stages - 1));
            assertEquals(100.0 / (stages - 1), progress(seed, 1));
        }
    }

    private static AgriSeed seed(int stages) {
        IAgriPlant plant = (IAgriPlant) Proxy.newProxyInstance(IAgriPlant.class.getClassLoader(),
                new Class<?>[]{IAgriPlant.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getGrowthStages")) return stages;
                    throw new UnsupportedOperationException(method.getName());
                });
        return new AgriSeed(plant, new PlantStats());
    }

    private static double progress(AgriSeed seed, int stage) {
        TileEntityCrop crop = new TileEntityCrop() {
            @Override public boolean hasSeed() { return seed != null; }
            @Override public AgriSeed getSeed() { return seed; }
            @Override public int getGrowthStage() { return stage; }
        };
        return (double) new MethodGetGrowthStage().onMethodCalled(crop)[0];
    }
}
