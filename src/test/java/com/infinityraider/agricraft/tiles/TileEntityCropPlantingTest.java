package com.infinityraider.agricraft.tiles;

import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.api.v1.requirement.ICondition;
import com.infinityraider.agricraft.api.v1.requirement.IGrowthRequirement;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.api.v1.soil.IAgriSoil;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import com.infinityraider.agricraft.api.v1.util.MethodResult;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.growthrequirement.GrowthReqBuilder;
import java.lang.reflect.Proxy;
import java.util.Collection;
import java.util.Collections;
import java.util.function.Consumer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TileEntityCropPlantingTest {
    private static final BlockPos CROP_POS = new BlockPos(10, 64, 10);

    @Test
    void plantingRequiresCorrectSoilLightBlocksAndHeadroom() {
        Bootstrap.register();
        PlantingWorld world = new PlantingWorld();
        TileEntityCrop crop = new TileEntityCrop() {
            @Override public void markForUpdate() { }
        };
        crop.setWorld(world);
        crop.setPos(CROP_POS);

        IAgriSoil farmland = new IAgriSoil() {
            @Override public String getId() { return "farmland"; }
            @Override public String getName() { return "Farmland"; }
            @Override public Collection<FuzzyStack> getVarients() {
                return Collections.singletonList(new FuzzyStack(new ItemStack(Blocks.FARMLAND)));
            }
        };
        IGrowthRequirement requirements = new GrowthReqBuilder().addSoil(farmland).setMinLight(10)
                .addCondition(new ICondition() {
                    @Override public boolean isMet(IBlockAccess access, BlockPos pos) {
                        return access.getBlockState(pos.down(2)).getBlock() == Blocks.IRON_BLOCK;
                    }
                    @Override public void addDescription(Consumer<String> consumer) { }
                    @Override public int getComplexity() { return 1; }
                }).build();
        IAgriPlant plant = (IAgriPlant) Proxy.newProxyInstance(IAgriPlant.class.getClassLoader(),
                new Class<?>[]{IAgriPlant.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getGrowthRequirement")) return requirements;
                    throw new AssertionError("Unexpected plant method: " + method.getName());
                });
        AgriSeed seed = new AgriSeed(plant, new PlantStats());

        world.soil = Blocks.DIRT.getDefaultState();
        assertRejected(crop, seed);
        world.soil = Blocks.FARMLAND.getDefaultState();
        world.light = 9;
        assertRejected(crop, seed);
        world.light = 10;
        world.condition = Blocks.STONE.getDefaultState();
        assertRejected(crop, seed);
        world.condition = Blocks.IRON_BLOCK.getDefaultState();
        world.above = Blocks.STONE.getDefaultState();
        assertRejected(crop, seed);
        world.above = Blocks.AIR.getDefaultState();
        assertEquals(MethodResult.SUCCESS, crop.onApplySeeds(seed, null));
        assertSame(seed, crop.getSeed());
    }

    private static void assertRejected(TileEntityCrop crop, AgriSeed seed) {
        assertEquals(MethodResult.FAIL, crop.onApplySeeds(seed, null));
        assertFalse(crop.hasSeed());
    }

    private static class PlantingWorld extends World {
        private IBlockState soil = Blocks.FARMLAND.getDefaultState();
        private IBlockState condition = Blocks.IRON_BLOCK.getDefaultState();
        private IBlockState above = Blocks.AIR.getDefaultState();
        private int light = 15;

        private PlantingWorld() {
            super(null, null, new WorldProviderSurface(), new Profiler(), false);
        }

        @Override public IBlockState getBlockState(BlockPos pos) {
            if (pos.equals(CROP_POS.down())) return soil;
            if (pos.equals(CROP_POS.down(2))) return condition;
            if (pos.equals(CROP_POS.up())) return above;
            return Blocks.AIR.getDefaultState();
        }

        @Override public int getLightFromNeighbors(BlockPos pos) { return light; }
        @Override protected IChunkProvider createChunkProvider() { throw new UnsupportedOperationException(); }
        @Override protected boolean isChunkLoaded(int chunkX, int chunkZ, boolean allowEmpty) { return false; }
    }
}
