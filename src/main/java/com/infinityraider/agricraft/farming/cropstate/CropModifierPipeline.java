package com.infinityraider.agricraft.farming.cropstate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;

/**
 * Evaluates modifiers using the fixed pipeline:
 * {@code base -> SET (highest priority, temporary wins ties, then latest order) -> ADD -> MULTIPLY -> clamp}.
 */
public final class CropModifierPipeline {
    public static final int MAX_HARVEST_TRIALS = 64;
    public static final int MAX_PRODUCT_AMOUNT = 256;
    public static final int MIN_GROWTH_STAGES = CropStageMath.MIN_STAGES;
    public static final int MAX_GROWTH_STAGES = CropStageMath.MAX_STAGES;

    private CropModifierPipeline() {
    }

    public static int evaluateGrowthStages(int baseStages, @Nullable CropModifierStore persistent) {
        double raw = evaluateScalar(baseStages, CropModifierTarget.GROWTH_STAGES,
                CropModifierStore.SCALAR_QUALIFIER, persistent, null);
        return clampIntFloor(raw, MIN_GROWTH_STAGES, MAX_GROWTH_STAGES);
    }

    public static double evaluateChance(double base, CropModifierTarget target,
                                        @Nullable CropModifierStore persistent,
                                        @Nullable CropModifierStore temporary) {
        double raw = evaluateScalar(base, target, CropModifierStore.SCALAR_QUALIFIER, persistent, temporary);
        return clampChance(raw);
    }

    public static double evaluateProductChance(double base, @Nullable String productId, int index,
                                               @Nullable CropModifierStore persistent,
                                               @Nullable CropModifierStore temporary) {
        double raw = evaluateProduct(base, CropModifierTarget.PRODUCT_CHANCE, productId, index, persistent, temporary);
        return clampChance(raw);
    }

    public static int evaluateHarvestTrials(int baseTrials,
                                            @Nullable CropModifierStore persistent,
                                            @Nullable CropModifierStore temporary) {
        double raw = evaluateScalar(baseTrials, CropModifierTarget.HARVEST_TRIALS,
                CropModifierStore.SCALAR_QUALIFIER, persistent, temporary);
        return clampIntFloor(raw, 0, MAX_HARVEST_TRIALS);
    }

    public static int evaluateProductAmount(int baseAmount, @Nullable String productId, int index,
                                            @Nullable CropModifierStore persistent,
                                            @Nullable CropModifierStore temporary) {
        double raw = evaluateProduct(baseAmount, CropModifierTarget.PRODUCT_AMOUNT, productId, index, persistent, temporary);
        return clampIntFloor(raw, 0, MAX_PRODUCT_AMOUNT);
    }

    public static double evaluateScalar(double base, CropModifierTarget target, String qualifier,
                                        @Nullable CropModifierStore persistent,
                                        @Nullable CropModifierStore temporary) {
        Collection<CropModifierEntry> pEntries = persistent == null
                ? java.util.Collections.emptyList()
                : persistent.getEntries(target, qualifier);
        Collection<CropModifierEntry> tEntries = temporary == null
                ? java.util.Collections.emptyList()
                : temporary.getEntries(target, qualifier);
        return combine(base, pEntries, tEntries);
    }

    public static double evaluateProduct(double base, CropModifierTarget target,
                                         @Nullable String productId, int index,
                                         @Nullable CropModifierStore persistent,
                                         @Nullable CropModifierStore temporary) {
        List<CropModifierEntry> pEntries = collectProductEntries(persistent, target, productId, index);
        List<CropModifierEntry> tEntries = collectProductEntries(temporary, target, productId, index);
        return combine(base, pEntries, tEntries);
    }

    private static List<CropModifierEntry> collectProductEntries(@Nullable CropModifierStore store,
                                                                 CropModifierTarget target,
                                                                 @Nullable String productId, int index) {
        if (store == null || store.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<CropModifierEntry> result = new ArrayList<>();
        result.addAll(store.getEntries(target, CropModifierStore.productIndexQualifier(index)));
        if (productId != null && !productId.isEmpty()) {
            result.addAll(store.getEntries(target, CropModifierStore.productIdQualifier(productId)));
        }
        return result;
    }

    private static double combine(double base,
                                  Collection<CropModifierEntry> persistentEntries,
                                  Collection<CropModifierEntry> temporaryEntries) {
        if (persistentEntries.isEmpty() && temporaryEntries.isEmpty()) {
            return base;
        }
        CropModifierEntry winningSet = null;
        boolean winningIsTemp = false;
        double addSum = 0.0;
        double mulProduct = 1.0;

        for (CropModifierEntry entry : persistentEntries) {
            switch (entry.getOp()) {
                case SET:
                    if (isBetterSet(entry, false, winningSet, winningIsTemp)) {
                        winningSet = entry;
                        winningIsTemp = false;
                    }
                    break;
                case ADD:
                    addSum += entry.getValue();
                    break;
                case MULTIPLY:
                    mulProduct *= entry.getValue();
                    break;
            }
        }

        for (CropModifierEntry entry : temporaryEntries) {
            switch (entry.getOp()) {
                case SET:
                    if (isBetterSet(entry, true, winningSet, winningIsTemp)) {
                        winningSet = entry;
                        winningIsTemp = true;
                    }
                    break;
                case ADD:
                    addSum += entry.getValue();
                    break;
                case MULTIPLY:
                    mulProduct *= entry.getValue();
                    break;
            }
        }

        double current = winningSet != null ? winningSet.getValue() : base;
        current = (current + addSum) * mulProduct;
        return Double.isFinite(current) ? current : base;
    }

    private static boolean isBetterSet(CropModifierEntry candidate, boolean candidateTemp,
                                       @Nullable CropModifierEntry current, boolean currentTemp) {
        if (current == null) return true;
        if (candidate.getPriority() != current.getPriority()) {
            return candidate.getPriority() > current.getPriority();
        }
        if (candidateTemp != currentTemp) {
            return candidateTemp;
        }
        return candidate.getOrder() >= current.getOrder();
    }

    private static double clampChance(double value) {
        if (!Double.isFinite(value) || value <= 0.0) return 0.0;
        if (value >= 1.0) return 1.0;
        return value;
    }

    private static int clampIntFloor(double value, int min, int max) {
        if (!Double.isFinite(value)) return min;
        long floored = (long) Math.floor(value);
        if (floored <= min) return min;
        if (floored >= max) return max;
        return (int) floored;
    }
}
