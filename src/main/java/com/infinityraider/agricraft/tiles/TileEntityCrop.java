package com.infinityraider.agricraft.tiles;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriTexture;
import com.google.common.base.Objects;
import com.google.common.base.Preconditions;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.crop.IAgriCrop;
import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.api.v1.misc.IAgriDisplayable;
import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.api.v1.requirement.IGrowthRequirement;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.api.v1.soil.IAgriSoil;
import com.infinityraider.agricraft.api.v1.stat.IAgriStat;
import com.infinityraider.agricraft.api.v1.util.MethodResult;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import com.infinityraider.agricraft.farming.cropstate.CropHarvestSource;
import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import com.infinityraider.agricraft.farming.cropstate.CropModifierPipeline;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.cropstate.CropModifierTarget;
import com.infinityraider.agricraft.farming.cropstate.CropPlantSource;
import com.infinityraider.agricraft.farming.cropstate.CropRemoveReason;
import com.infinityraider.agricraft.farming.cropstate.CropScriptHooks;
import com.infinityraider.agricraft.farming.cropstate.CropStageMath;
import com.infinityraider.agricraft.init.AgriItems;
import com.infinityraider.agricraft.reference.AgriCraftConfig;
import com.infinityraider.agricraft.reference.AgriNBT;
import com.infinityraider.agricraft.reference.Constants;
import com.infinityraider.infinitylib.block.tile.TileEntityBase;
import com.infinityraider.infinitylib.utility.MessageUtil;
import com.infinityraider.infinitylib.utility.debug.IDebuggable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class TileEntityCrop extends TileEntityBase implements IAgriCrop, IDebuggable, IAgriDisplayable {

    private static final EnumFacing[] SPREAD_DIRECTIONS = EnumFacing.HORIZONTALS;

    private AgriSeed seed;
    private int growthStage;
    private boolean crossCrop = false;
    @Nullable
    private CropInstanceState scriptState;
    private transient boolean writingSyncTag = false;
    private transient boolean brokenAlready = false;

    public static final class FertilizeOutcome {
        public static final FertilizeOutcome REJECTED = new FertilizeOutcome(false, false);

        private final boolean applied;
        private final boolean consumeItem;

        public FertilizeOutcome(boolean applied, boolean consumeItem) {
            this.applied = applied;
            this.consumeItem = consumeItem;
        }

        public boolean isApplied() {
            return applied;
        }

        public boolean shouldConsumeItem() {
            return consumeItem;
        }
    }

    private static final class HarvestExecution {
        final boolean cancelled;
        final int resetStage;
        final List<ItemStack> drops;

        HarvestExecution(boolean cancelled, int resetStage, List<ItemStack> drops) {
            this.cancelled = cancelled;
            this.resetStage = resetStage;
            this.drops = drops;
        }
    }

    public CropInstanceState snapshotScriptState() {
        return this.scriptState == null ? new CropInstanceState() : this.scriptState.copy();
    }

    public boolean hasScriptState() {
        return this.scriptState != null && !this.scriptState.isEmpty();
    }

    @Nullable
    public CropModifierStore getPersistentModifiers() {
        return this.scriptState == null ? null : this.scriptState.getModifiers();
    }

    public void commitScriptState(@Nullable CropInstanceState next) {
        commitScriptStateAndStage(next, this.growthStage);
    }

    public void commitScriptStateAndStage(@Nullable CropInstanceState next, int nextStage) {
        CropInstanceState previous = this.scriptState;
        CropInstanceState normalized = (next == null || next.isEmpty()) ? null : next.copy();
        boolean visualSame = previous == null
                ? (normalized == null || !normalized.hasVisualState())
                : previous.visualEquals(normalized);
        boolean dataSame = previous == null
                ? normalized == null
                : previous.dataEquals(normalized);
        this.scriptState = normalized;
        boolean stageChanged = this.growthStage != nextStage;
        this.growthStage = nextStage;
        if (stageChanged || !visualSame) {
            this.markForUpdate();
        } else if (!dataSame) {
            this.markDirty();
        }
    }

    // =========================================================================
    // Event Methods
    // <editor-fold>
    // =========================================================================
    @Override
    @Nonnull
    public MethodResult onGrowthTick() {
        return onGrowthTick(CropGrowthSource.NATURAL, null);
    }

    @Nonnull
    public MethodResult onGrowthTick(@Nonnull CropGrowthSource source, @Nullable EntityPlayer player) {
        // If remote world, pass.
        if (this.isRemote()) {
            return MethodResult.PASS;
        }

        // Otherwise attempt to do something with the event.
        if (this.isCrossCrop() && AgriCraftConfig.crossOverChance > this.getRandom().nextDouble()) {
            this.crossOver();
            return MethodResult.SUCCESS;
        } else if (!this.hasSeed()) {
            this.spawn();
            return MethodResult.SUCCESS;
        } else if (this.isMature()) {
            this.spread();
            return MethodResult.SUCCESS;
        } else {
            return tryGrowImmature(source, player);
        }
    }

    private MethodResult tryGrowImmature(CropGrowthSource source, @Nullable EntityPlayer player) {
        CropScriptHooks.Handler hooks = CropScriptHooks.get();
        CropModifierStore persistent = this.getPersistentModifiers();
        boolean hasGrowthHook = hooks.hasAnyGrowthListeners();
        boolean hasGrowthMod = persistent != null && persistent.hasAnyForTarget(CropModifierTarget.GROWTH_CHANCE);

        if (!hasGrowthHook && !hasGrowthMod) {
            if ((this.seed.getPlant().getGrowthChanceBase()
                    + this.seed.getStat().getGrowth() * this.seed.getPlant().getGrowthChanceBonus())
                    * AgriCraftConfig.growthMultiplier > this.getRandom().nextDouble()) {
                this.applyGrowthTick(source, player);
                return MethodResult.SUCCESS;
            }
            return MethodResult.FAIL;
        }

        boolean baseFertile = this.isFertile();
        CropScriptHooks.GrowthCheckResult check = hasGrowthHook
                ? hooks.onGrowthCheck(this, source, player, baseFertile)
                : new CropScriptHooks.GrowthCheckResult(false, baseFertile, 1, null);
        if (check.isCancelled() || !check.isFertile() || check.getGrowthStep() <= 0 || this.isMature()) {
            return MethodResult.FAIL;
        }

        double baseChance = this.seed.getPlant().getGrowthChanceBase()
                + this.seed.getStat().getGrowth() * this.seed.getPlant().getGrowthChanceBonus();
        double effectiveChance = CropModifierPipeline.evaluateChance(
                baseChance, CropModifierTarget.GROWTH_CHANCE, this.getPersistentModifiers(), check.getTemporaryModifiers());
        if (effectiveChance * AgriCraftConfig.growthMultiplier > this.getRandom().nextDouble()) {
            this.advanceGrowthStage(check.getGrowthStep(), source, player);
            return MethodResult.SUCCESS;
        }
        return MethodResult.FAIL;
    }

    @Override
    @Nonnull
    public MethodResult onApplySeeds(@Nonnull AgriSeed seed, @Nullable EntityPlayer player) {
        return onApplySeeds(seed, player, inferPlantSource(player), null, null);
    }

    @Nonnull
    public MethodResult onApplySeeds(@Nonnull AgriSeed seed, @Nullable EntityPlayer player, @Nullable ItemStack seedStack) {
        return onApplySeeds(seed, player, inferPlantSource(player), seedStack, null);
    }

    @Nonnull
    public MethodResult onApplySeeds(@Nonnull AgriSeed seed, @Nullable EntityPlayer player,
                                     @Nonnull CropPlantSource source, @Nullable ItemStack seedStack,
                                     @Nullable CropInstanceState initialState) {
        return onApplySeeds(seed, player, source, seedStack, initialState, 0);
    }

    @Nonnull
    public MethodResult onApplySeeds(@Nonnull AgriSeed seed, @Nullable EntityPlayer player,
                                     @Nonnull CropPlantSource source, @Nullable ItemStack seedStack,
                                     @Nullable CropInstanceState initialState, int initialStage) {
        // Ensure seed is valid.
        Preconditions.checkNotNull(seed, "`7Cannot apply a null seed!`r");

        // If on client side do nothing!
        if (this.isRemote()) {
            return MethodResult.PASS;
        }

        // If this is a cross-crop or has a plant, do nothing!
        if (this.isCrossCrop() || this.hasSeed()) {
            return MethodResult.FAIL;
        }

        final World world = this.getWorld();
        final IGrowthRequirement requirement = seed.getPlant().getGrowthRequirement();
        final String failure;
        if (!requirement.hasValidSoil(world, pos)) {
            failure = "agricraft_message.invalidSoil";
        } else if (!world.isAirBlock(pos.up())) {
            failure = "agricraft_message.blockedCrop";
        } else if (!requirement.hasValidLight(world, pos)) {
            failure = "agricraft_message.invalidLight";
        } else if (!requirement.hasValidConditions(world, pos)) {
            failure = "agricraft_message.unmetConditions";
        } else {
            CropInstanceState finalState = initialState;
            int finalStage = initialStage;
            if (CropScriptHooks.get().hasAnyPlantListeners()) {
                CropScriptHooks.PlantResult plantResult = CropScriptHooks.get()
                        .onPlant(this, seed, source, player, seedStack, initialState, initialStage);
                if (plantResult.isCancelled()) {
                    return MethodResult.FAIL;
                }
                finalState = plantResult.getCommittedState();
                finalStage = plantResult.getCommittedStage();
            }
            return this.setSeedWithState(seed, finalState, finalStage) ? MethodResult.SUCCESS : MethodResult.FAIL;
        }
        MessageUtil.messagePlayer(player, "`7" + AgriCore.getTranslator().translate(failure) + "`r");
        return MethodResult.FAIL;
    }

    private static CropPlantSource inferPlantSource(@Nullable EntityPlayer player) {
        return (player == null || player instanceof FakePlayer)
                ? CropPlantSource.AUTOMATED
                : CropPlantSource.PLAYER;
    }

    private static CropHarvestSource inferHarvestSource(@Nullable EntityPlayer player) {
        return (player == null || player instanceof FakePlayer)
                ? CropHarvestSource.AUTOMATED
                : CropHarvestSource.HARVEST;
    }

    @Override
    @Nonnull
    public MethodResult onApplyCrops(@Nullable EntityPlayer player) {
        // If on client side do nothing!
        if (this.isRemote()) {
            return MethodResult.PASS;
        }

        // If this is a cross-crop or has a plant, do nothing!
        if (this.isCrossCrop() || this.hasSeed()) {
            return MethodResult.FAIL;
        }

        // Set the crop to be a cross-crop.
        final boolean wasSet = this.setCrossCrop(true);

        // Notify of success.
        return wasSet ? MethodResult.SUCCESS : MethodResult.FAIL;
    }

    @Override
    @Nonnull
    public MethodResult onBroken(@Nonnull Consumer<ItemStack> consumer, @Nullable EntityPlayer player) {
        return onBroken(consumer, player, CropRemoveReason.BREAK);
    }

    @Nonnull
    public MethodResult onBroken(@Nonnull Consumer<ItemStack> consumer, @Nullable EntityPlayer player,
                                 @Nonnull CropRemoveReason reason) {
        // Verify the consumer is not null.
        Preconditions.checkNotNull(consumer);

        // If on client side do nothing!
        if (this.isRemote()) {
            return MethodResult.PASS;
        }

        if (this.brokenAlready) {
            return MethodResult.PASS;
        }
        this.brokenAlready = true;

        CropScriptHooks.RemoveResult removeResult = CropScriptHooks.RemoveResult.EMPTY;
        if (this.hasSeed() && CropScriptHooks.get().hasAnyRemoveListeners()) {
            removeResult = CropScriptHooks.get().onRemove(this, reason, player);
        }

        // Drop drops if should drop.
        if (player == null || !player.isCreative()) {
            this.collectDrops(consumer, CropHarvestSource.BREAK, player, true, true, true, removeResult);
        }

        // Remove the block.
        this.getWorld().removeTileEntity(pos);
        this.getWorld().setBlockToAir(pos);

        // The operation was a success.
        return MethodResult.SUCCESS;
    }

    // =========================================================================
    // Event Methods
    // </editor-fold>
    // =========================================================================
    // =========================================================================
    // Misc. Methods
    // <editor-fold>
    // =========================================================================
    public void getDrops(@Nonnull Consumer<ItemStack> consumer, boolean includeCropSticks, boolean includeSeeds, boolean includeProducts) {
        collectDrops(consumer, CropHarvestSource.BREAK, null, includeCropSticks, includeSeeds, includeProducts,
                CropScriptHooks.RemoveResult.EMPTY);
    }

    private void collectDrops(@Nonnull Consumer<ItemStack> consumer, @Nonnull CropHarvestSource harvestSource,
                              @Nullable EntityPlayer player, boolean includeCropSticks, boolean includeSeeds,
                              boolean includeProducts, @Nonnull CropScriptHooks.RemoveResult removeResult) {
        // Check that the consumer is not null.
        Preconditions.checkNotNull(consumer);

        // Perform crop stick drop.
        if (includeCropSticks) {
            consumer.accept(new ItemStack(AgriItems.getInstance().CROPS, this.isCrossCrop() ? 2 : 1));
        }
        if (this.hasSeed()) {
            if (includeSeeds) {
                double baseSeedChance = this.seed.getPlant().getSeedDropChanceBase()
                        + this.growthStage * this.seed.getPlant().getSeedDropChanceBonus();
                double effectiveSeedChance = CropModifierPipeline.evaluateChance(
                        baseSeedChance, CropModifierTarget.SEED_DROP_CHANCE,
                        this.getPersistentModifiers(), removeResult.getTemporaryModifiers());
                if (effectiveSeedChance > this.getRandom().nextDouble()) {
                    ItemStack seedStack = this.getSeed().toStack();
                    applyExplicitSeedDropNbt(seedStack, removeResult.getSeedDropExtraNbt());
                    consumer.accept(seedStack);
                }
            }
            if (includeProducts && this.isMature()) {
                HarvestExecution exec = collectHarvestProducts(harvestSource, player);
                if (!exec.cancelled) {
                    exec.drops.forEach(consumer);
                    if (CropScriptHooks.get().hasAnyHarvestListeners()) {
                        CropScriptHooks.get().onHarvested(this, harvestSource, player, exec.drops, 0);
                    }
                }
            }
        }
    }

    private static void applyExplicitSeedDropNbt(ItemStack seedStack, @Nullable NBTTagCompound extraNbt) {
        if (extraNbt == null || extraNbt.isEmpty() || seedStack.isEmpty()) {
            return;
        }
        NBTTagCompound tag = seedStack.hasTagCompound() ? seedStack.getTagCompound().copy() : new NBTTagCompound();
        for (String key : extraNbt.getKeySet()) {
            tag.setTag(key, extraNbt.getTag(key).copy());
        }
        seedStack.setTagCompound(tag);
    }

    private HarvestExecution collectHarvestProducts(CropHarvestSource source, @Nullable EntityPlayer player) {
        CropScriptHooks.HarvestPrepareResult prepare = CropScriptHooks.get().hasAnyHarvestListeners()
                ? CropScriptHooks.get().onHarvestPrepare(this, source, player)
                : CropScriptHooks.HarvestPrepareResult.DEFAULT;
        if (prepare.isCancelled()) {
            return new HarvestExecution(true, prepare.getResetStage(), java.util.Collections.emptyList());
        }

        CropModifierStore persistent = this.getPersistentModifiers();
        CropModifierStore temporary = prepare.getTemporaryModifiers();
        int baseTrials = (this.seed.getStat().getGain() + 3) / 3;
        int trials = CropModifierPipeline.evaluateHarvestTrials(baseTrials, persistent, temporary);
        List<ItemStack> drops = new ArrayList<>();
        IAgriPlant plant = this.seed.getPlant();
        Random rand = this.getRandom();
        for (int t = 0; t < trials; t++) {
            if (plant instanceof JsonPlant) {
                ((JsonPlant) plant).getHarvestProductsWithModifiers(drops::add, rand, persistent, temporary);
            } else {
                plant.getHarvestProducts(drops::add, this, this.seed.getStat(), rand);
            }
        }
        for (ItemStack extra : prepare.getExtraDrops()) {
            if (extra != null && !extra.isEmpty()) {
                drops.add(extra.copy());
            }
        }
        return new HarvestExecution(false, prepare.getResetStage(), drops);
    }

    // =========================================================================
    // Misc. Methods
    // </editor-fold>
    // =========================================================================
    // =========================================================================
    // ISeedProvider Methods
    // <editor-fold>
    // =========================================================================
    @Override
    public boolean hasSeed() {
        return (this.seed != null);
    }

    @Override
    public AgriSeed getSeed() {
        return this.seed;
    }

    @Override
    public boolean acceptsSeed(@Nullable AgriSeed seed) {
        return (!this.crossCrop) && (this.seed == null || seed == null);
    }

    /**
     * This sets the seed for this crop. Using null will remove the seed. If
     * this call changes the value for seed: - It will first reset the growth
     * stage back to zero. - Then it will make sure that markForUpdate gets
     * called, if setGrowthStage didn't do it already. - And then it will return
     * true. Otherwise it will return false, indicating there was no change and
     * no update.
     *
     * @param seed the seed to associate with this instance.
     * @return true if this changed the seed and caused an update.
     */
    @Override
    public boolean setSeed(@Nullable AgriSeed seed) {
        return setSeedWithState(seed, null);
    }

    public boolean setSeedWithState(@Nullable AgriSeed seed, @Nullable CropInstanceState initialState) {
        return setSeedWithState(seed, initialState, 0);
    }

    public boolean setSeedWithState(@Nullable AgriSeed seed, @Nullable CropInstanceState initialState, int initialStage) {
        CropInstanceState normalized = seed == null || initialState == null ? null : initialState.copy();
        int stage = 0;
        if (seed != null && (initialStage != 0 || normalized != null)) {
            int base = seed.getPlant().getGrowthStages();
            int effective = CropModifierPipeline.evaluateGrowthStages(base,
                    normalized == null ? null : normalized.getModifiers());
            stage = Math.max(0, Math.min(effective - 1, initialStage));
            if (normalized != null) {
                if (normalized.getCanonicalStep() <= 0.0 && (initialStage != 0 || effective != base)) {
                    normalized.applyStage(CropStageMath.setExplicitStage(base, effective, stage), base, effective);
                } else {
                    normalized.setEffectiveStages(effective != base || normalized.isMatureLocked() ? effective : 0);
                }
                if (normalized.isMatureLocked()) stage = effective - 1;
                if (normalized.isEmpty()) normalized = null;
            }
        }
        // Check if the new value is already equal to the current seed and state.
        if (Objects.equal(this.seed, seed)
                && ((seed != null && initialState == null && initialStage == 0) || this.growthStage == stage)
                && ((this.scriptState == null && normalized == null)
                || (this.scriptState != null && this.scriptState.dataEquals(normalized)))) {
            // No change to make.
            return false;
        }

        // Otherwise set the seed to the new value.
        this.seed = seed;

        // Reset the growth stage.
        this.growthStage = stage;

        // Replace or clear single-crop script state.
        this.scriptState = normalized;

        // Mark the tile for an update.
        this.markForUpdate();

        // Finally report that a change and an update did occur.
        return true;
    }

    public boolean applyMutatedSeed(@Nonnull AgriSeed mutatedSeed) {
        return applyCrossSeed(mutatedSeed, CropPlantSource.MUTATION);
    }

    public boolean applyCrossSeed(@Nonnull AgriSeed crossedSeed, @Nonnull CropPlantSource source) {
        if (this.isRemote()) return false;
        CropInstanceState finalState = null;
        int finalStage = 0;
        if (CropScriptHooks.get().hasAnyPlantListeners()) {
            CropScriptHooks.PlantResult result = CropScriptHooks.get()
                    .onPlant(this, crossedSeed, source, null, null, null);
            if (result.isCancelled()) {
                return false;
            }
            finalState = result.getCommittedState();
            finalStage = result.getCommittedStage();
        }
        this.setCrossCrop(false);
        this.setSeedWithState(crossedSeed, finalState, finalStage);
        return true;
    }

    public boolean applySpreadSeed(@Nonnull AgriSeed incoming, boolean overtake) {
        if (this.isRemote()) return false;
        CropInstanceState finalState = null;
        int finalStage = 0;
        if (CropScriptHooks.get().hasAnyPlantListeners()) {
            CropScriptHooks.PlantResult result = CropScriptHooks.get()
                    .onPlant(this, incoming, CropPlantSource.SPREAD, null, null, null);
            if (result.isCancelled()) {
                return false;
            }
            finalState = result.getCommittedState();
            finalStage = result.getCommittedStage();
        }
        if (overtake && this.hasSeed() && CropScriptHooks.get().hasAnyRemoveListeners()) {
            CropScriptHooks.get().onRemove(this, CropRemoveReason.OVERTAKE, null);
        }
        if (overtake) {
            this.setCrossCrop(false);
        }
        this.setSeedWithState(incoming, finalState, finalStage);
        return true;
    }

    // =========================================================================
    // ISeedProvider Methods
    // </editor-fold>
    // =========================================================================
    // =========================================================================
    // IAgriCrop Methods
    // -------------------------------------------------------------------------
    // The following methods were added due to a ForgeGradle obfuscation bug.
    // See: https://github.com/MinecraftForge/ForgeGradle/issues/205
    // <editor-fold>
    // =========================================================================
    @Override
    public BlockPos getCropPos() {
        return this.getPos();
    }

    @Override
    public World getCropWorld() {
        return this.getWorld();
    }

    // =========================================================================
    // IAgriCrop Methods
    // </editor-fold>
    // =========================================================================
    // =========================================================================
    // Misc.
    // =========================================================================
    @Override
    public boolean isCrossCrop() {
        return crossCrop;
    }

    @Override
    public boolean setCrossCrop(boolean status) {
        // If remote, change was failure.
        if (this.isRemote()) {
            return false;
        }

        // If we have a plant, change was a failure.
        if (this.hasSeed()) {
            return false;
        }

        // If the new state does not differ, change was a failure.
        if (this.crossCrop == status) {
            return false;
        }

        // Otherwise perform change.
        this.crossCrop = status;
        SoundType type = Blocks.PLANKS.getSoundType(null, null, null, null);
        this.getWorld().playSound(null, (double) ((float) xCoord() + 0.5F), (double) ((float) yCoord() + 0.5F), (double) ((float) zCoord() + 0.5F), type.getPlaceSound(), SoundCategory.BLOCKS, (type.getVolume() + 1.0F) / 2.0F, type.getPitch() * 0.8F);
        this.markForUpdate();

        // Operation was a success!
        return true;
    }

    @Override
    public int getGrowthStage() {
        return this.growthStage;
    }

    @Override
    public boolean setGrowthStage(int stage) {
        // If remote, abort! No change to report.
        if (this.isRemote()) {
            return false;
        }

        if (this.hasSeed()) {
            int base = getBaseGrowthStages();
            int effective = getEffectiveGrowthStages();
            return applyStage(CropStageMath.setExplicitStage(base, effective, stage), base, effective);
        }
        if (stage != 0) {
            AgriCore.getCoreLogger().warn("Can't set a non-zero growth stage when a crop has no seed!");
        }
        if (this.growthStage == 0) return false;
        this.growthStage = 0;
        this.markForUpdate();
        return true;
    }

    private void advanceGrowthStage(int delta, CropGrowthSource source, @Nullable EntityPlayer player) {
        CropScriptHooks.Handler hooks = CropScriptHooks.get();
        boolean notifyGrown = hooks.hasAnyGrownListeners();
        int fromStage = this.growthStage;
        boolean wasMature = notifyGrown && this.isMature();
        int base = getBaseGrowthStages();
        int effective = getEffectiveGrowthStages();
        applyStage(CropStageMath.advanceGrowth(base, effective, fromStage,
                scriptState == null ? 0.0 : scriptState.getCanonicalStep(),
                scriptState != null && scriptState.isMatureLocked(), delta), base, effective);
        if (notifyGrown) {
            int toStage = this.growthStage;
            boolean becameMature = !wasMature && this.isMature();
            if (toStage != fromStage || becameMature) {
                hooks.onGrown(this, source, player, fromStage, toStage, becameMature);
            }
        }
    }

    private boolean applyStage(CropStageMath.StageSnapshot next, int base, int effective) {
        boolean visualChanged = this.growthStage != next.getStage();
        boolean canonicalChanged = false;
        this.growthStage = next.getStage();
        if (scriptState != null || effective != base) {
            if (scriptState == null) scriptState = new CropInstanceState();
            int prevEffective = scriptState.getEffectiveStages();
            boolean prevLocked = scriptState.isMatureLocked();
            canonicalChanged = scriptState.getCanonicalStep() != next.getCanonicalStep();
            scriptState.applyStage(next, base, effective);
            visualChanged |= prevEffective != scriptState.getEffectiveStages() || prevLocked != scriptState.isMatureLocked();
        }
        if (visualChanged) {
            this.markForUpdate();
        } else if (canonicalChanged) {
            this.markDirty();
        }
        return visualChanged;
    }

    @Override
    public boolean isFertile(@Nullable IAgriPlant plant) {
        return (plant != null)
                && this.getWorld().isAirBlock(this.pos.up())
                && plant.getGrowthRequirement().isMet(this.getWorld(), pos);
    }

    @SideOnly(Side.CLIENT)
    public float getCropHeight() {
        return this.hasSeed() ? this.getSeed().getPlant().getHeight(getBlockMetadata()) : Constants.UNIT * 13;
    }

    @Override
    public boolean isMature() {
        return this.hasSeed() && ((scriptState != null && scriptState.isMatureLocked())
                || this.getGrowthStage() >= this.getEffectiveGrowthStages() - 1);
    }

    public int getBaseGrowthStages() {
        return this.hasSeed() ? this.getSeed().getPlant().getGrowthStages() : 0;
    }

    public int getEffectiveGrowthStages() {
        if (!this.hasSeed()) return 0;
        int base = this.getBaseGrowthStages();
        if (scriptState != null) {
            if (scriptState.getModifiers().hasAnyForTarget(CropModifierTarget.GROWTH_STAGES)) {
                return CropModifierPipeline.evaluateGrowthStages(base, scriptState.getModifiers());
            }
            if (scriptState.getEffectiveStages() > 0) return scriptState.getEffectiveStages();
        }
        return Math.max(1, base);
    }

    public int getTextureCount() {
        if (!this.hasSeed()) return 0;
        IAgriPlant plant = this.getSeed().getPlant();
        return plant instanceof JsonPlant ? ((JsonPlant) plant).getTextureCount() : Math.max(1, plant.getGrowthStages());
    }

    public int getMappedRenderStage() {
        if (!this.hasSeed()) return 0;
        int count = this.getTextureCount();
        if (scriptState != null && scriptState.getRenderStageOverride() >= 0) {
            return Math.max(0, Math.min(count - 1, scriptState.getRenderStageOverride()));
        }
        return AgriTexture.mapStageToTextureIndex(this.getGrowthStage(), this.getEffectiveGrowthStages(), this.isMature(), count);
    }

    public boolean isVisuallyMature() {
        if (!this.hasSeed()) return false;
        if (scriptState != null && scriptState.getRenderStageOverride() >= 0) {
            return scriptState.getRenderStageOverride() >= Math.max(1, getTextureCount()) - 1;
        }
        return this.isMature();
    }

    @Override
    @Nonnull
    public Optional<IAgriSoil> getSoil() {
        final IBlockState state = this.getWorld().getBlockState(this.pos.down());
        return AgriApi.getSoilRegistry().get(state);
    }

    // =========================================================================
    // IWeedable Methods
    // =========================================================================
    public boolean spawn() {
        // If in remote world, abort!
        if (this.isRemote()) {
            return false;
        }

        // If already have plant, abort!
        if (this.hasSeed()) {
            return false;
        }

        // Attempt to spawn plant.
        for (IAgriPlant p : AgriApi.getPlantRegistry().all()) {
            if (p.getSpawnChance() > this.getRandom().nextDouble() && this.isFertile(p)) {
                AgriSeed spawned = new AgriSeed(p, new PlantStats());
                CropInstanceState finalState = null;
                int finalStage = 0;
                if (CropScriptHooks.get().hasAnyPlantListeners()) {
                    CropScriptHooks.PlantResult result = CropScriptHooks.get()
                            .onPlant(this, spawned, CropPlantSource.SPAWN, null, null, null);
                    if (result.isCancelled()) {
                        continue;
                    }
                    finalState = result.getCommittedState();
                    finalStage = result.getCommittedStage();
                }
                this.setCrossCrop(false);
                this.setSeedWithState(spawned, finalState, finalStage);
                return true;
            }
        }

        // The operation was a failure.
        return false;
    }

    public boolean spread() {
        // If remote, abort.
        if (this.isRemote()) {
            return false;
        }

        // If don't have plant, abort.
        if (this.seed == null) {
            return false;
        }

        final AgriSeed source = this.seed;
        final IAgriPlant plant = source.getPlant();
        final double spreadChance = plant.getSpreadChance();
        final World world = this.getWorld();
        final Random random = this.getRandom();

        // Roll random first: most spread attempts fail, so they do not need a tile lookup.
        // Tile entity lookups and soil matching are expensive
        for (EnumFacing direction : SPREAD_DIRECTIONS) {
            if (spreadChance <= random.nextDouble()) {
                continue;
            }

            final TileEntity tile = world.getTileEntity(pos.offset(direction));
            if (!(tile instanceof IAgriCrop)) {
                continue;
            }

            final IAgriCrop crop = (IAgriCrop) tile;
            final AgriSeed other = crop.getSeed();
            if (other == null) {
                // Cross-crops cannot receive spread seeds, so avoid their soil check too.
                if (crop.isCrossCrop()) {
                    continue;
                }
                if (plant.getGrowthRequirement().hasValidSoil(world, crop.getCropPos())) {
                    if (crop instanceof TileEntityCrop) {
                        if (((TileEntityCrop) crop).applySpreadSeed(source, false)) {
                            return true;
                        }
                    } else {
                        crop.setSeed(source);
                        return true;
                    }
                }
            } else if (canOvertake(source, other, random)
                    && plant.getGrowthRequirement().hasValidSoil(world, crop.getCropPos())) {
                if (crop instanceof TileEntityCrop) {
                    if (((TileEntityCrop) crop).applySpreadSeed(source, true)) {
                        return true;
                    }
                } else {
                    crop.setCrossCrop(false);
                    crop.setSeed(source);
                    return true;
                }
            }
        }

        // The spreading failed.
        return false;
    }

    public static boolean canOvertake(@Nonnull AgriSeed overtaker, @Nonnull AgriSeed victim, @Nonnull Random rand) {
        return overtaker.getPlant().isAggressive()
                && victim.getStat().getStrength() < overtaker.getStat().getStrength() * rand.nextDouble();
    }

    // =========================================================================
    // IAgriFertilizable Methods
    // =========================================================================
    @Override
    public boolean acceptsFertilizer(@Nullable IAgriFertilizer fertilizer) {
        // If the fertilizer is null, then well, no.
        if (fertilizer == null) {
            return false;
        } // First check if this is a cross crops. In all other cases this is a regular crop.
        else if (this.crossCrop) {
            // This is a cross crop.
            // + A cross over (e.g. mutation) can occur if both requirements are met.
            // - Otherwise the fertilizer usage is blocked by returning false.
            return AgriCraftConfig.fertilizerMutation && fertilizer.canTriggerMutation();
        } else if (!this.hasSeed()) {
            // This is a regular crop, AND it is empty.
            // + Random plants (such as weeds) have a chance to spawn.
            return true;
        } else {
            // This is a regular crop, AND it has a plant, AND that plant allows boosts from fertilizers.
            // + Immature plants can grow.
            // + Fully grown plants have a chance to spread clones to neighboring crops
            // return true;
            // This is a regular crop, AND it has a plant, AND that plant does NOT allow fertilizers.
            // - Block the consumption and application of the fertilizer by returning false.
            // return false;
            return this.getSeed().getPlant().isFertilizable();
        }
    }

    @Override
    @Nonnull
    public MethodResult onApplyFertilizer(@Nullable IAgriFertilizer fertilizer, @Nonnull Random rand) {
        Preconditions.checkNotNull(rand);
        if (this.isRemote()) {
            return MethodResult.PASS;
        }
        FertilizeOutcome outcome = applyFertilizerWithContext(fertilizer, rand, null, null, null);
        return outcome.isApplied() ? MethodResult.SUCCESS : MethodResult.FAIL;
    }

    @Nonnull
    public FertilizeOutcome applyFertilizerWithContext(@Nullable IAgriFertilizer fertilizer, @Nonnull Random rand,
                                                       @Nullable EntityPlayer player,
                                                       @Nullable ItemStack fertilizerStack,
                                                       @Nullable String fertilizerId) {
        Preconditions.checkNotNull(rand);
        if (this.isRemote() || fertilizer == null) {
            return FertilizeOutcome.REJECTED;
        }
        if (this.crossCrop || !this.hasSeed()) {
            if (!this.acceptsFertilizer(fertilizer)) {
                return FertilizeOutcome.REJECTED;
            }
            this.onGrowthTick(CropGrowthSource.FERTILIZER, player);
            return new FertilizeOutcome(true, true);
        }

        boolean defaultAllowed = this.seed.getPlant().isFertilizable();
        if (!CropScriptHooks.get().hasAnyFertilizeListeners()) {
            if (!defaultAllowed) {
                return FertilizeOutcome.REJECTED;
            }
            this.onGrowthTick(CropGrowthSource.FERTILIZER, player);
            return new FertilizeOutcome(true, true);
        }

        CropScriptHooks.FertilizeResult result = CropScriptHooks.get().onFertilize(
                this, fertilizer, player, fertilizerStack, fertilizerId, defaultAllowed);
        if (result.isCancelled() || !result.isAllowed()) {
            return FertilizeOutcome.REJECTED;
        }
        if (!result.isSkipDefaultGrowth()) {
            this.onGrowthTick(CropGrowthSource.FERTILIZER, player);
        }
        return new FertilizeOutcome(true, result.isConsumeItem());
    }

    // =========================================================================
    // IHarvestable methods.
    // =========================================================================
    @Override
    @Nonnull
    public MethodResult onHarvest(@Nonnull Consumer<ItemStack> consumer, @Nullable EntityPlayer player) {
        // Check that consumer is not null.
        Preconditions.checkNotNull(consumer);

        // Skip harvest if remote.
        if (this.isRemote()) {
            return MethodResult.PASS;
        } else if (this.isCrossCrop()) {
            if (this.setCrossCrop(false)) {
                consumer.accept(new ItemStack(AgriItems.getInstance().CROPS, 1));
            }
            return MethodResult.SUCCESS;
        } else if (this.canBeHarvested()) {
            CropHarvestSource source = inferHarvestSource(player);
            HarvestExecution exec = collectHarvestProducts(source, player);
            if (exec.cancelled) {
                return MethodResult.FAIL;
            }
            this.setGrowthStage(exec.resetStage);
            if (CropScriptHooks.get().hasAnyHarvestListeners()) {
                CropScriptHooks.get().onHarvested(this, source, player, exec.drops, this.growthStage);
            }
            exec.drops.forEach(consumer);
            return MethodResult.SUCCESS;
        } else {
            return MethodResult.PASS;
        }
    }

    // =========================================================================
    // IRakeable methods.
    // =========================================================================
    @Override
    public boolean onRaked(@Nonnull Consumer<ItemStack> consumer, @Nullable EntityPlayer player) {
        // Check that consumer is valid.
        Preconditions.checkNotNull(consumer);
        // Actually do something.
        if (!this.isRemote() && this.canBeRaked()) {
            CropScriptHooks.RemoveResult removeResult = CropScriptHooks.get().hasAnyRemoveListeners()
                    ? CropScriptHooks.get().onRemove(this, CropRemoveReason.RAKE, player)
                    : CropScriptHooks.RemoveResult.EMPTY;
            this.collectDrops(consumer, CropHarvestSource.RAKE, player, false,
                    AgriCraftConfig.enableRakingSeedDrops, AgriCraftConfig.enableRakingItemDrops, removeResult);
            this.setSeed(null);
            return true;
        } else {
            return false;
        }
    }

    // =========================================================================
    // Other
    // =========================================================================
    @Override
    public NBTTagCompound getUpdateTag() {
        this.writingSyncTag = true;
        try {
            return super.getUpdateTag();
        } finally {
            this.writingSyncTag = false;
        }
    }

    @Override
    public void writeTileNBT(@Nonnull NBTTagCompound tag) {
        Preconditions.checkNotNull(tag);
        tag.setBoolean(AgriNBT.CROSS_CROP, crossCrop);
        tag.setInteger(AgriNBT.META, growthStage);
        if (this.hasSeed()) {
            this.getSeed().getStat().writeToNBT(tag);
            tag.setString(AgriNBT.SEED, this.getSeed().getPlant().getId());
        }
        if (this.scriptState != null) {
            if (this.writingSyncTag) {
                this.scriptState.writeSyncNBT(tag);
            } else if (!this.scriptState.isEmpty()) {
                this.scriptState.writeFullNBT(tag);
            }
        }
    }

    @Override
    public void readTileNBT(@Nonnull NBTTagCompound tag) {
        Preconditions.checkNotNull(tag);
        final IAgriStat stat = AgriApi.getStatRegistry().valueOf(tag).orElse(null);
        final IAgriPlant plant = AgriApi.getPlantRegistry().get(tag.getString(AgriNBT.SEED)).orElse(null);
        if (stat != null && plant != null) {
            this.seed = new AgriSeed(plant, stat);
        } else {
            this.seed = null;
        }
        this.growthStage = tag.getInteger(AgriNBT.META);
        this.crossCrop = tag.getBoolean(AgriNBT.CROSS_CROP);
        CropInstanceState loaded = new CropInstanceState();
        loaded.readFullNBT(tag);
        if (this.hasSeed() && loaded.getModifiers().hasAnyForTarget(CropModifierTarget.GROWTH_STAGES)) {
            int base = this.getBaseGrowthStages();
            int effective = CropModifierPipeline.evaluateGrowthStages(base, loaded.getModifiers());
            loaded.setEffectiveStages(effective != base || loaded.isMatureLocked() ? effective : 0);
            this.growthStage = loaded.isMatureLocked() ? effective - 1
                    : Math.max(0, Math.min(effective - 1, this.growthStage));
        } else if (this.hasSeed() && loaded.isMatureLocked() && loaded.getCanonicalStep() > 0.0) {
            int base = Math.max(1, this.getBaseGrowthStages());
            loaded.setEffectiveStages(base);
            this.growthStage = base - 1;
        }
        this.scriptState = loaded.isEmpty() ? null : loaded;
    }

    /**
     * Apply a GROWTH increment
     */
    public void applyGrowthTick() {
        this.applyGrowthTick(CropGrowthSource.NATURAL, null);
    }

    private void applyGrowthTick(CropGrowthSource source, @Nullable EntityPlayer player) {
        // If remote, abort.
        if (this.isRemote()) {
            return;
        }

        // If have no plant, abort.
        if (!this.hasSeed()) {
            return;
        }

        // If mature, abort.
        if (this.isMature()) {
            return;
        }

        // If not fertile, abort.
        if (!this.isFertile()) {
            return;
        }

        // Apply the growth tick.
        this.advanceGrowthStage(1, source, player);
    }

    /**
     * the code that makes the crop cross with neighboring crops
     */
    public void crossOver() {
        AgriApi.getMutationEngine().attemptCross(this, this.getWorld().rand);
    }

    @Override
    public void addServerDebugInfo(@Nonnull Consumer<String> consumer) {
        Preconditions.checkNotNull(consumer);
        consumer.accept("CROP:");
        if (this.crossCrop) {
            consumer.accept(" - This is a crosscrop");
        } else if (this.hasSeed()) {
            final IAgriPlant plant = this.getSeed().getPlant();
            final IAgriStat stat = this.getSeed().getStat();
            if (plant.isWeed()) {
                consumer.accept(" - This crop has weeds");
            } else {
                consumer.accept(" - This crop has a plant");
            }
            consumer.accept(" - Plant: " + plant.getPlantName());
            consumer.accept(" - Id: " + plant.getId());
            consumer.accept(" - Stage: " + this.getGrowthStage());
            int effective = this.getEffectiveGrowthStages();
            int base = this.getBaseGrowthStages();
            consumer.accept(" - Stages: " + effective);
            if (effective != base) consumer.accept(" - Base Stages: " + base);
            if (scriptState != null && scriptState.isMatureLocked()) consumer.accept(" - Mature Locked: true");
            consumer.accept(" - Meta: " + this.getGrowthStage());
            consumer.accept(" - Growth: " + stat.getGrowth());
            consumer.accept(" - Gain: " + stat.getGain());
            consumer.accept(" - Strength: " + stat.getStrength());
            consumer.accept(" - Fertile: " + this.isFertile());
            consumer.accept(" - Mature: " + this.isMature());
            consumer.accept(" - AgriSoil: " + plant.getGrowthRequirement().getSoils().stream()
                    .findFirst().map(IAgriSoil::getId).orElse("None")
            );
        } else {
            consumer.accept(" - This crop has no plant");
        }
    }

    @Override
    public void addClientDebugInfo(@Nonnull Consumer<String> consumer) {
        Preconditions.checkNotNull(consumer);
        if (this.hasSeed()) {
            IAgriPlant plant = this.getSeed().getPlant();
            int frame = this.getMappedRenderStage();
            consumer.accept(" - Texture: " + (plant instanceof JsonPlant ? ((JsonPlant) plant).getPrimaryPlantTextureByFrame(frame)
                    : plant.getPrimaryPlantTexture(frame)));
        }
    }

    @Override
    public void addDisplayInfo(@Nonnull Consumer<String> information) {
        // Validate
        Preconditions.checkNotNull(information);

        // Add Soil Information
        information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.soil") + ": " + this.getSoil().map(IAgriSoil::getName).orElse("Unknown"));

        if (this.hasSeed()) {
            // Fetch the plant.
            final IAgriPlant plant = this.getSeed().getPlant();
            // Fetch the stat.
            final IAgriStat stat = this.getSeed().getStat();

            //Add the SEED name.
            information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.seed") + ": " + plant.getSeedName());
            //Add the GROWTH.
            if (this.isMature()) {
                information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.growth") + ": " + AgriCore.getTranslator().translate("agricraft_tooltip.mature"));
            } else {
                information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.growth") + ": " + (int) (100.0 * (this.getGrowthStage() + 1) / this.getEffectiveGrowthStages()) + "%");
            }
            //Add the ANALYZED data.
            if (stat.isAnalyzed()) {
                stat.addStats(information);
            } else {
                information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.analyzed"));
            }
            //Add the fertility information.
            information.accept(AgriCore.getTranslator().translate(this.isFertile() ? "agricraft_tooltip.fertile" : "agricraft_tooltip.notFertile"));
            if (this.scriptState != null && this.scriptState.hasVisualState()) {
                this.scriptState.getTooltipsView().values().forEach(information);
            }
        } else {
            information.accept(AgriCore.getTranslator().translate("agricraft_tooltip.empty"));
        }

    }
}
