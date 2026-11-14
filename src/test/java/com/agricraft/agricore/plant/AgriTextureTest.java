package com.agricraft.agricore.plant;

import com.google.gson.Gson;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AgriTextureTest {
    @Test
    void constructorPreservesOneEightAndSixteenStagesAndCopiesInput() {
        for (int count : new int[]{1, 8, 16}) {
            String[] stages = new String[count];
            Arrays.fill(stages, "minecraft:blocks/wheat_stage_0");
            AgriTexture texture = new AgriTexture(AgriRenderType.HASH, "minecraft:items/seeds_wheat", stages);
            stages[0] = "changed";
            assertEquals(count, texture.getGrowthStages());
            assertEquals("minecraft:blocks/wheat_stage_0", texture.getPlantTexture(0));
            assertTrue(texture.validate());
            assertEquals(count, new Gson().fromJson(new Gson().toJson(texture), AgriTexture.class).getGrowthStages());
        }
    }

    @Test
    void noArgumentDefaultStillHasEightStages() {
        assertEquals(8, new AgriTexture().getGrowthStages());
    }

    @Test
    void invalidStageCountsFailValidation() {
        assertFalse(new AgriTexture(AgriRenderType.HASH, "minecraft:items/seeds_wheat", new String[0]).validate());
        assertFalse(new AgriTexture(AgriRenderType.HASH, "minecraft:items/seeds_wheat", new String[17]).validate());
    }
}
