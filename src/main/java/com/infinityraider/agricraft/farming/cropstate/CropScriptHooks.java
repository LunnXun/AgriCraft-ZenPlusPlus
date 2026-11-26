package com.infinityraider.agricraft.farming.cropstate;

import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;

/**
 * Pure-Java runtime hook bridge between core AgriCraft crops and CraftTweaker script dispatchers.
 */
public final class CropScriptHooks {
    public interface Handler {
        boolean hasAnyPlantListeners();

        boolean hasAnyInteractListeners();

        boolean hasAnyFertilizeListeners();

        boolean hasAnyGrowthListeners();

        boolean hasAnyGrownListeners();

        boolean hasAnyHarvestListeners();

        boolean hasAnyRemoveListeners();

        default PlantResult onPlant(TileEntityCrop crop, AgriSeed seed, CropPlantSource source,
                            @Nullable EntityPlayer player, @Nullable ItemStack seedStack,
                            @Nullable CropInstanceState initialState) {
            return onPlant(crop, seed, source, player, seedStack, initialState, 0);
        }

        PlantResult onPlant(TileEntityCrop crop, AgriSeed seed, CropPlantSource source,
                            @Nullable EntityPlayer player, @Nullable ItemStack seedStack,
                            @Nullable CropInstanceState initialState, int initialStage);

        boolean onInteract(TileEntityCrop crop, EntityPlayer player, EnumHand hand, ItemStack heldItem);

        FertilizeResult onFertilize(TileEntityCrop crop, IAgriFertilizer fertilizer,
                                    @Nullable EntityPlayer player, @Nullable ItemStack fertilizerStack,
                                    @Nullable String fertilizerId, boolean defaultAllowed);

        GrowthCheckResult onGrowthCheck(TileEntityCrop crop, CropGrowthSource source,
                                        @Nullable EntityPlayer player, boolean baseFertile);

        void onGrown(TileEntityCrop crop, CropGrowthSource source, @Nullable EntityPlayer player,
                     int fromStage, int toStage, boolean becameMature);

        HarvestPrepareResult onHarvestPrepare(TileEntityCrop crop, CropHarvestSource source,
                                              @Nullable EntityPlayer player);

        void onHarvested(TileEntityCrop crop, CropHarvestSource source, @Nullable EntityPlayer player,
                         List<ItemStack> drops, int resetStage);

        RemoveResult onRemove(TileEntityCrop crop, CropRemoveReason reason, @Nullable EntityPlayer player);

        boolean shouldKeepDataOnTrowel(String plantId, boolean globalDefault);
    }

    public static final class PlantResult {
        public static final PlantResult ALLOW_EMPTY = new PlantResult(false, null);

        private final boolean cancelled;
        @Nullable
        private final CropInstanceState committedState;
        private final int committedStage;

        public PlantResult(boolean cancelled, @Nullable CropInstanceState committedState) {
            this(cancelled, committedState, 0);
        }

        public PlantResult(boolean cancelled, @Nullable CropInstanceState committedState, int committedStage) {
            this.cancelled = cancelled;
            this.committedState = committedState;
            this.committedStage = committedStage;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        @Nullable
        public CropInstanceState getCommittedState() {
            return committedState;
        }

        public int getCommittedStage() {
            return committedStage;
        }
    }

    public static final class FertilizeResult {
        private final boolean cancelled;
        private final boolean allowed;
        private final boolean consumeItem;
        private final boolean skipDefaultGrowth;

        public FertilizeResult(boolean cancelled, boolean allowed, boolean consumeItem, boolean skipDefaultGrowth) {
            this.cancelled = cancelled;
            this.allowed = allowed;
            this.consumeItem = consumeItem;
            this.skipDefaultGrowth = skipDefaultGrowth;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public boolean isAllowed() {
            return allowed;
        }

        public boolean isConsumeItem() {
            return consumeItem;
        }

        public boolean isSkipDefaultGrowth() {
            return skipDefaultGrowth;
        }
    }

    public static final class GrowthCheckResult {
        private final boolean cancelled;
        private final boolean fertile;
        private final int growthStep;
        @Nullable
        private final CropModifierStore temporaryModifiers;

        public GrowthCheckResult(boolean cancelled, boolean fertile, int growthStep,
                                 @Nullable CropModifierStore temporaryModifiers) {
            this.cancelled = cancelled;
            this.fertile = fertile;
            this.growthStep = Math.max(0, growthStep);
            this.temporaryModifiers = temporaryModifiers;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public boolean isFertile() {
            return fertile;
        }

        public int getGrowthStep() {
            return growthStep;
        }

        @Nullable
        public CropModifierStore getTemporaryModifiers() {
            return temporaryModifiers;
        }
    }

    public static final class HarvestPrepareResult {
        public static final HarvestPrepareResult DEFAULT = new HarvestPrepareResult(
                false, 0, null, Collections.emptyList());

        private final boolean cancelled;
        private final int resetStage;
        @Nullable
        private final CropModifierStore temporaryModifiers;
        private final List<ItemStack> extraDrops;

        public HarvestPrepareResult(boolean cancelled, int resetStage,
                                    @Nullable CropModifierStore temporaryModifiers,
                                    List<ItemStack> extraDrops) {
            this.cancelled = cancelled;
            this.resetStage = Math.max(0, resetStage);
            this.temporaryModifiers = temporaryModifiers;
            this.extraDrops = extraDrops == null ? Collections.emptyList() : extraDrops;
        }

        public boolean isCancelled() {
            return cancelled;
        }

        public int getResetStage() {
            return resetStage;
        }

        @Nullable
        public CropModifierStore getTemporaryModifiers() {
            return temporaryModifiers;
        }

        public List<ItemStack> getExtraDrops() {
            return extraDrops;
        }
    }

    public static final class RemoveResult {
        public static final RemoveResult EMPTY = new RemoveResult(null, null);

        @Nullable
        private final CropModifierStore temporaryModifiers;
        @Nullable
        private final NBTTagCompound seedDropExtraNbt;

        public RemoveResult(@Nullable CropModifierStore temporaryModifiers,
                            @Nullable NBTTagCompound seedDropExtraNbt) {
            this.temporaryModifiers = temporaryModifiers;
            this.seedDropExtraNbt = seedDropExtraNbt;
        }

        @Nullable
        public CropModifierStore getTemporaryModifiers() {
            return temporaryModifiers;
        }

        @Nullable
        public NBTTagCompound getSeedDropExtraNbt() {
            return seedDropExtraNbt;
        }
    }

    public static final Handler NOOP = new Handler() {
        @Override public boolean hasAnyPlantListeners() { return false; }
        @Override public boolean hasAnyInteractListeners() { return false; }
        @Override public boolean hasAnyFertilizeListeners() { return false; }
        @Override public boolean hasAnyGrowthListeners() { return false; }
        @Override public boolean hasAnyGrownListeners() { return false; }
        @Override public boolean hasAnyHarvestListeners() { return false; }
        @Override public boolean hasAnyRemoveListeners() { return false; }

        @Override
        public PlantResult onPlant(TileEntityCrop crop, AgriSeed seed, CropPlantSource source,
                                   @Nullable EntityPlayer player, @Nullable ItemStack seedStack,
                                   @Nullable CropInstanceState initialState, int initialStage) {
            return new PlantResult(false, initialState, initialStage);
        }

        @Override
        public boolean onInteract(TileEntityCrop crop, EntityPlayer player, EnumHand hand, ItemStack heldItem) {
            return false;
        }

        @Override
        public FertilizeResult onFertilize(TileEntityCrop crop, IAgriFertilizer fertilizer,
                                           @Nullable EntityPlayer player, @Nullable ItemStack fertilizerStack,
                                           @Nullable String fertilizerId, boolean defaultAllowed) {
            return new FertilizeResult(false, defaultAllowed, true, false);
        }

        @Override
        public GrowthCheckResult onGrowthCheck(TileEntityCrop crop, CropGrowthSource source,
                                               @Nullable EntityPlayer player, boolean baseFertile) {
            return new GrowthCheckResult(false, baseFertile, 1, null);
        }

        @Override
        public void onGrown(TileEntityCrop crop, CropGrowthSource source, @Nullable EntityPlayer player,
                            int fromStage, int toStage, boolean becameMature) {
        }

        @Override
        public HarvestPrepareResult onHarvestPrepare(TileEntityCrop crop, CropHarvestSource source,
                                                     @Nullable EntityPlayer player) {
            return HarvestPrepareResult.DEFAULT;
        }

        @Override
        public void onHarvested(TileEntityCrop crop, CropHarvestSource source, @Nullable EntityPlayer player,
                                List<ItemStack> drops, int resetStage) {
        }

        @Override
        public RemoveResult onRemove(TileEntityCrop crop, CropRemoveReason reason, @Nullable EntityPlayer player) {
            return RemoveResult.EMPTY;
        }

        @Override
        public boolean shouldKeepDataOnTrowel(String plantId, boolean globalDefault) {
            return globalDefault;
        }
    };

    private static volatile Handler handler = NOOP;

    private CropScriptHooks() {
    }

    public static Handler get() {
        return handler;
    }

    public static void setHandler(@Nullable Handler next) {
        handler = next == null ? NOOP : next;
    }

    public static void reset() {
        handler = NOOP;
    }
}
