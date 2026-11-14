package com.infinityraider.agricraft.compat.computer.methods;

import com.infinityraider.agricraft.tiles.TileEntityCrop;

public class MethodGetGrowthStage extends MethodBaseCrop {

    public MethodGetGrowthStage() {
        super("getGrowthStage");
    }

    @Override
    protected Object[] onMethodCalled(TileEntityCrop crop) {
        if (!crop.hasSeed()) {
            return new Object[]{0.0};
        }
        int lastStage = crop.getSeed().getPlant().getGrowthStages() - 1;
        double growthStage = lastStage <= 0 ? 100.0 : 100.0 * crop.getGrowthStage() / lastStage;
        return new Object[]{growthStage};
    }
}
