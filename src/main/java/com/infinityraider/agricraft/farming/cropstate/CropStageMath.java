package com.infinityraider.agricraft.farming.cropstate;

public final class CropStageMath {
    public static final int MIN_STAGES = 1;
    public static final int MAX_STAGES = 64;
    private static final double FLOOR_EPSILON = 1e-9;
    private static final double IMMATURE_MARGIN = 1e-6;

    private CropStageMath() {
    }

    public static StageSnapshot reconcile(int baseStages, int prevEffectiveStages, int newEffectiveStages,
                                          int currentStage, double canonicalStep, boolean matureLocked) {
        int base = clamp(baseStages, MIN_STAGES, MAX_STAGES);
        int previous = clamp(prevEffectiveStages, MIN_STAGES, MAX_STAGES);
        int effective = clamp(newEffectiveStages, MIN_STAGES, MAX_STAGES);
        canonicalStep = initialStep(currentStage, canonicalStep);
        if (matureLocked || currentStage >= previous - 1 || effective == 1) {
            return mature(base, effective, canonicalStep);
        }
        if (effective >= base) {
            int step = Math.max(1, (int) Math.floor(canonicalStep + FLOOR_EPSILON));
            return step >= effective ? mature(base, effective, canonicalStep)
                    : new StageSnapshot(step - 1, canonicalStep, false);
        }
        if (canonicalStep + FLOOR_EPSILON >= base) {
            return mature(base, effective, canonicalStep);
        }
        int scaledStep = Math.max(1, (int) Math.floor(canonicalStep * effective / base + FLOOR_EPSILON));
        return new StageSnapshot(Math.min(scaledStep, effective - 1) - 1, canonicalStep, false);
    }

    public static StageSnapshot advanceGrowth(int baseStages, int effectiveStages, int currentStage,
                                              double canonicalStep, boolean matureLocked, int delta) {
        canonicalStep = initialStep(currentStage, canonicalStep);
        if (matureLocked || currentStage >= effectiveStages - 1 || effectiveStages <= 1) {
            return mature(baseStages, effectiveStages, canonicalStep);
        }
        if (delta <= 0) {
            return new StageSnapshot(clamp(currentStage, 0, effectiveStages - 1), canonicalStep, false);
        }
        int targetStage = (int) Math.min(effectiveStages - 1, (long) Math.max(0, currentStage) + delta);
        if (targetStage >= effectiveStages - 1) {
            return mature(baseStages, effectiveStages, canonicalStep);
        }
        if (effectiveStages >= baseStages) {
            return new StageSnapshot(targetStage, targetStage + 1.0, false);
        }
        double stepWeight = (double) baseStages / effectiveStages;
        double nextCanonical = Math.min(baseStages - IMMATURE_MARGIN,
                Math.max(canonicalStep + delta * stepWeight, (targetStage + 1) * stepWeight));
        return new StageSnapshot(targetStage, nextCanonical, false);
    }

    public static StageSnapshot setExplicitStage(int baseStages, int effectiveStages, int targetStage) {
        int clamped = clamp(targetStage, 0, effectiveStages - 1);
        if (clamped >= effectiveStages - 1) {
            return mature(baseStages, effectiveStages, 0.0);
        }
        double canonicalStep = clamped + 1.0;
        if (effectiveStages < baseStages && clamped != 0) {
            canonicalStep = Math.min(baseStages - IMMATURE_MARGIN, canonicalStep * ((double) baseStages / effectiveStages));
        }
        return new StageSnapshot(clamped, canonicalStep, false);
    }

    private static double initialStep(int stage, double canonicalStep) {
        return canonicalStep <= 0.0 ? Math.max(1.0, stage + 1.0) : canonicalStep;
    }

    private static StageSnapshot mature(int baseStages, int effectiveStages, double canonicalStep) {
        return new StageSnapshot(effectiveStages - 1, Math.max(canonicalStep, Math.max(baseStages, effectiveStages)), true);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static final class StageSnapshot {
        private final int stage;
        private final double canonicalStep;
        private final boolean matureLocked;

        public StageSnapshot(int stage, double canonicalStep, boolean matureLocked) {
            this.stage = stage;
            this.canonicalStep = canonicalStep;
            this.matureLocked = matureLocked;
        }

        public int getStage() { return stage; }

        public double getCanonicalStep() { return canonicalStep; }

        public boolean isMatureLocked() { return matureLocked; }
    }
}
