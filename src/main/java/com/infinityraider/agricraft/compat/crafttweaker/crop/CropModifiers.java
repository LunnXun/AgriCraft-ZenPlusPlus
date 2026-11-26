package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.farming.cropstate.CropModifierOp;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.cropstate.CropModifierTarget;
import crafttweaker.annotations.ZenRegister;
import javax.annotation.Nullable;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropModifiers")
public final class CropModifiers {
    private final CropModifierStore store;
    private final boolean allowGrowthStages;
    @Nullable
    private final Runnable onStageModifierChanged;

    public CropModifiers(CropModifierStore store) {
        this(store, true, null);
    }

    public CropModifiers(CropModifierStore store, boolean allowGrowthStages, @Nullable Runnable onStageModifierChanged) {
        this.store = store;
        this.allowGrowthStages = allowGrowthStages;
        this.onStageModifierChanged = onStageModifierChanged;
    }

    @ZenMethod
    public void setGrowthStages(String name, String op, double value) {
        setGrowthStages(name, op, value, 0);
    }

    @ZenMethod
    public void setGrowthStages(String name, String op, double value, int priority) {
        requireGrowthStagesAllowed();
        store.put(CropModifierTarget.GROWTH_STAGES, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
        stageModifierChanged();
    }

    @ZenMethod
    public boolean removeGrowthStages(String name) {
        requireGrowthStagesAllowed();
        boolean removed = store.remove(CropModifierTarget.GROWTH_STAGES, CropModifierStore.SCALAR_QUALIFIER, name);
        stageModifierChanged();
        return removed;
    }

    @ZenMethod
    public boolean hasGrowthStages(String name) {
        return store.has(CropModifierTarget.GROWTH_STAGES, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    private void requireGrowthStagesAllowed() {
        if (!allowGrowthStages) {
            throw new IllegalStateException("Growth stage modifiers can only be used on persistent event.crop.modifiers, not temporary event.modifiers");
        }
    }

    private void stageModifierChanged() {
        if (allowGrowthStages && onStageModifierChanged != null) {
            onStageModifierChanged.run();
        }
    }

    @ZenMethod
    public void setGrowthChance(String name, String op, double value) {
        setGrowthChance(name, op, value, 0);
    }

    @ZenMethod
    public void setGrowthChance(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public boolean removeGrowthChance(String name) {
        return store.remove(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public boolean hasGrowthChance(String name) {
        return store.has(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public void setHarvestTrials(String name, String op, double value) {
        setHarvestTrials(name, op, value, 0);
    }

    @ZenMethod
    public void setHarvestTrials(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public boolean removeHarvestTrials(String name) {
        return store.remove(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public boolean hasHarvestTrials(String name) {
        return store.has(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public void setSeedDropChance(String name, String op, double value) {
        setSeedDropChance(name, op, value, 0);
    }

    @ZenMethod
    public void setSeedDropChance(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public boolean removeSeedDropChance(String name) {
        return store.remove(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public boolean hasSeedDropChance(String name) {
        return store.has(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    public void setProductChance(String productId, String name, String op, double value) {
        setProductChance(productId, name, op, value, 0);
    }

    @ZenMethod
    public void setProductChance(String productId, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public void setProductChance(int productIndex, String name, String op, double value) {
        setProductChance(productIndex, name, op, value, 0);
    }

    @ZenMethod
    public void setProductChance(int productIndex, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public boolean removeProductChance(String productId, String name) {
        return store.remove(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    public boolean removeProductChance(int productIndex, String name) {
        return store.remove(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    public boolean hasProductChance(String productId, String name) {
        return store.has(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    public boolean hasProductChance(int productIndex, String name) {
        return store.has(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    public void setProductAmount(String productId, String name, String op, double value) {
        setProductAmount(productId, name, op, value, 0);
    }

    @ZenMethod
    public void setProductAmount(String productId, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public void setProductAmount(int productIndex, String name, String op, double value) {
        setProductAmount(productIndex, name, op, value, 0);
    }

    @ZenMethod
    public void setProductAmount(int productIndex, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    public boolean removeProductAmount(String productId, String name) {
        return store.remove(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    public boolean removeProductAmount(int productIndex, String name) {
        return store.remove(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    public boolean hasProductAmount(String productId, String name) {
        return store.has(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    public boolean hasProductAmount(int productIndex, String name) {
        return store.has(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    public boolean remove(String name) {
        boolean removedGrowthStages = hasGrowthStages(name);
        boolean removed = store.removeAllByName(name);
        if (removedGrowthStages) stageModifierChanged();
        return removed;
    }

    @ZenMethod
    public void clear() {
        boolean hadGrowthStages = store.hasAnyForTarget(CropModifierTarget.GROWTH_STAGES);
        store.clear();
        if (hadGrowthStages) stageModifierChanged();
    }

    @ZenGetter("empty")
    public boolean isEmpty() {
        return store.isEmpty();
    }
}
