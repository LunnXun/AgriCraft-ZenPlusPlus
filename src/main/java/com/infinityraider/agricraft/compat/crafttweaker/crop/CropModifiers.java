package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.farming.cropstate.CropModifierOp;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.cropstate.CropModifierTarget;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import javax.annotation.Nullable;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropModifiers")
@ZenDoc("Named modifier collection for crop properties (persistent via event.crop.modifiers, or temporary via event.modifiers).\nSupported op values: \"SET\" (\"OVERRIDE\"), \"ADD\" (\"ADDITION\"), \"MULTIPLY\" (\"MUL\" / \"MULT\" / \"MULTIPLICATION\").\nModifiers are applied in ascending priority order (default priority: 0).")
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
    @ZenDoc("Sets a named modifier for effective growth stages (priority 0). Only allowed on persistent event.crop.modifiers.")
    public void setGrowthStages(String name, String op, double value) {
        setGrowthStages(name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for effective growth stages with explicit priority. Only allowed on persistent event.crop.modifiers.")
    public void setGrowthStages(String name, String op, double value, int priority) {
        requireGrowthStagesAllowed();
        store.put(CropModifierTarget.GROWTH_STAGES, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
        stageModifierChanged();
    }

    @ZenMethod
    @ZenDoc("Removes the named growth stages modifier. Only allowed on persistent event.crop.modifiers.")
    public boolean removeGrowthStages(String name) {
        requireGrowthStagesAllowed();
        boolean removed = store.remove(CropModifierTarget.GROWTH_STAGES, CropModifierStore.SCALAR_QUALIFIER, name);
        stageModifierChanged();
        return removed;
    }

    @ZenMethod
    @ZenDoc("Returns true if a growth stages modifier with the given name exists.")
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
    @ZenDoc("Sets a named modifier for growth chance (priority 0). op: SET, ADD, or MULTIPLY.")
    public void setGrowthChance(String name, String op, double value) {
        setGrowthChance(name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for growth chance with explicit priority. op: SET, ADD, or MULTIPLY.")
    public void setGrowthChance(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Removes the named growth chance modifier and returns true if it existed.")
    public boolean removeGrowthChance(String name) {
        return store.remove(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Returns true if a growth chance modifier with the given name exists.")
    public boolean hasGrowthChance(String name) {
        return store.has(CropModifierTarget.GROWTH_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for harvest roll trials (priority 0). op: SET, ADD, or MULTIPLY.")
    public void setHarvestTrials(String name, String op, double value) {
        setHarvestTrials(name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for harvest roll trials with explicit priority. op: SET, ADD, or MULTIPLY.")
    public void setHarvestTrials(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Removes the named harvest trials modifier and returns true if it existed.")
    public boolean removeHarvestTrials(String name) {
        return store.remove(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Returns true if a harvest trials modifier with the given name exists.")
    public boolean hasHarvestTrials(String name) {
        return store.has(CropModifierTarget.HARVEST_TRIALS, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for seed drop chance (priority 0). op: SET, ADD, or MULTIPLY.")
    public void setSeedDropChance(String name, String op, double value) {
        setSeedDropChance(name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named modifier for seed drop chance with explicit priority. op: SET, ADD, or MULTIPLY.")
    public void setSeedDropChance(String name, String op, double value, int priority) {
        store.put(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER,
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Removes the named seed drop chance modifier and returns true if it existed.")
    public boolean removeSeedDropChance(String name) {
        return store.remove(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Returns true if a seed drop chance modifier with the given name exists.")
    public boolean hasSeedDropChance(String name) {
        return store.has(CropModifierTarget.SEED_DROP_CHANCE, CropModifierStore.SCALAR_QUALIFIER, name);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop chance modifier for the product with the given productId (priority 0).")
    public void setProductChance(String productId, String name, String op, double value) {
        setProductChance(productId, name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop chance modifier for the product with the given productId and explicit priority.")
    public void setProductChance(String productId, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop chance modifier for the product at the 0-based productIndex (priority 0).")
    public void setProductChance(int productIndex, String name, String op, double value) {
        setProductChance(productIndex, name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop chance modifier for the product at the 0-based productIndex with explicit priority.")
    public void setProductChance(int productIndex, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Removes the named product chance modifier targeting productId.")
    public boolean removeProductChance(String productId, String name) {
        return store.remove(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    @ZenDoc("Removes the named product chance modifier targeting productIndex.")
    public boolean removeProductChance(int productIndex, String name) {
        return store.remove(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    @ZenDoc("Returns true if the named product chance modifier exists for productId.")
    public boolean hasProductChance(String productId, String name) {
        return store.has(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    @ZenDoc("Returns true if the named product chance modifier exists for productIndex.")
    public boolean hasProductChance(int productIndex, String name) {
        return store.has(CropModifierTarget.PRODUCT_CHANCE, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop amount modifier for the product with the given productId (priority 0).")
    public void setProductAmount(String productId, String name, String op, double value) {
        setProductAmount(productId, name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop amount modifier for the product with the given productId and explicit priority.")
    public void setProductAmount(String productId, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop amount modifier for the product at the 0-based productIndex (priority 0).")
    public void setProductAmount(int productIndex, String name, String op, double value) {
        setProductAmount(productIndex, name, op, value, 0);
    }

    @ZenMethod
    @ZenDoc("Sets a named drop amount modifier for the product at the 0-based productIndex with explicit priority.")
    public void setProductAmount(int productIndex, String name, String op, double value, int priority) {
        store.put(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex),
                name, CropModifierOp.parse(op), value, priority);
    }

    @ZenMethod
    @ZenDoc("Removes the named product amount modifier targeting productId.")
    public boolean removeProductAmount(String productId, String name) {
        return store.remove(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    @ZenDoc("Removes the named product amount modifier targeting productIndex.")
    public boolean removeProductAmount(int productIndex, String name) {
        return store.remove(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    @ZenDoc("Returns true if the named product amount modifier exists for productId.")
    public boolean hasProductAmount(String productId, String name) {
        return store.has(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIdQualifier(productId), name);
    }

    @ZenMethod
    @ZenDoc("Returns true if the named product amount modifier exists for productIndex.")
    public boolean hasProductAmount(int productIndex, String name) {
        return store.has(CropModifierTarget.PRODUCT_AMOUNT, CropModifierStore.productIndexQualifier(productIndex), name);
    }

    @ZenMethod
    @ZenDoc("Removes all modifiers with the given name across every target.")
    public boolean remove(String name) {
        boolean removedGrowthStages = hasGrowthStages(name);
        boolean removed = store.removeAllByName(name);
        if (removedGrowthStages) stageModifierChanged();
        return removed;
    }

    @ZenMethod
    @ZenDoc("Removes all modifiers from this collection.")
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
