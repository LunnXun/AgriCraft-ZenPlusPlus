package com.infinityraider.agricraft.compat.crafttweaker;

import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.api.v1.seed.AgriSeed;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropFertilizeHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrownHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropGrowthCheckHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestPrepareHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropHarvestedHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropInteractHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropPlantHandler;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveEvent;
import com.infinityraider.agricraft.compat.crafttweaker.events.CropRemoveHandler;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import com.infinityraider.agricraft.farming.cropstate.CropHarvestSource;
import com.infinityraider.agricraft.farming.cropstate.CropInstanceState;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.cropstate.CropPlantSource;
import com.infinityraider.agricraft.farming.cropstate.CropRemoveReason;
import com.infinityraider.agricraft.farming.cropstate.CropScriptHooks;
import com.infinityraider.agricraft.tiles.TileEntityCrop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;

/**
 * Central startup-registered runtime event bus for AgriCraft Zen++ crop callbacks.
 * Executes listeners strictly in {@code Global -> Plant-specific} registration order with
 * per-callback draft/snapshot rollback on exception.
 */
public final class CropEventRegistry implements CropScriptHooks.Handler {
    public static final CropEventRegistry INSTANCE = new CropEventRegistry(ScriptTransactionCoordinator.GLOBAL);

    enum EventKind {
        PLANT,
        INTERACT,
        FERTILIZE,
        GROWTH_CHECK,
        GROWN,
        HARVEST_PREPARE,
        HARVESTED,
        REMOVE
    }

    static final class ListenerEntry {
        final EventKind kind;
        final Object handler;
        final String origin;
        final String scope;

        ListenerEntry(EventKind kind, Object handler, String origin, String scope) {
            this.kind = Objects.requireNonNull(kind, "kind");
            this.handler = Objects.requireNonNull(handler, "handler");
            this.origin = origin;
            this.scope = scope;
        }
    }

    static final class GlobalRegistration {
        final ListenerEntry entry;

        GlobalRegistration(EventKind kind, Object handler, String origin) {
            this.entry = new ListenerEntry(kind, handler, origin, "global");
        }
    }

    private final ScriptTransactionCoordinator coordinator;
    private final Map<EventKind, List<ListenerEntry>> globalListeners = new EnumMap<>(EventKind.class);
    private final Map<EventKind, Map<String, List<ListenerEntry>>> plantListeners = new EnumMap<>(EventKind.class);
    private final Map<String, Boolean> keepDataOnTrowel = new HashMap<>();
    private final CallbackErrorLimiter errorLimiter = new CallbackErrorLimiter();

    CropEventRegistry() {
        this(new ScriptTransactionCoordinator());
    }

    CropEventRegistry(ScriptTransactionCoordinator coordinator) {
        this.coordinator = coordinator;
        for (EventKind kind : EventKind.values()) {
            globalListeners.put(kind, new ArrayList<>());
            plantListeners.put(kind, new HashMap<>());
        }
    }

    boolean submitGlobal(EventKind kind, Object handler, String origin) {
        if (handler == null) {
            ScriptTransactionCoordinator.log("Ignoring null global crop event handler for " + kind);
            return false;
        }
        return coordinator.submit(new GlobalRegistration(kind, handler, origin), "global:" + kind);
    }

    public static void applyGlobalEvents() {
        INSTANCE.applyGlobal(false);
    }

    void applyGlobal(boolean close) {
        if (!coordinator.isAccepting()) return;
        List<GlobalRegistration> registrations = coordinator.take(GlobalRegistration.class);
        for (GlobalRegistration registration : registrations) {
            globalListeners.get(registration.entry.kind).add(registration.entry);
        }
        activate();
        if (close) {
            coordinator.close();
        }
    }

    void registerPlantPatch(String plantId, boolean replace, List<ListenerEntry> entries,
                            @Nullable Boolean keepOnTrowel) {
        if (replace) {
            for (EventKind kind : EventKind.values()) {
                plantListeners.get(kind).remove(plantId);
            }
            keepDataOnTrowel.remove(plantId);
        }
        if (keepOnTrowel != null) {
            keepDataOnTrowel.put(plantId, keepOnTrowel);
        }
        for (ListenerEntry entry : entries) {
            plantListeners.get(entry.kind).computeIfAbsent(plantId, ignored -> new ArrayList<>()).add(entry);
        }
        if (!entries.isEmpty() || keepOnTrowel != null) {
            activate();
        }
    }

    void activate() {
        CropScriptHooks.setHandler(this);
    }

    public void reset() {
        for (EventKind kind : EventKind.values()) {
            globalListeners.get(kind).clear();
            plantListeners.get(kind).clear();
        }
        keepDataOnTrowel.clear();
        errorLimiter.clear();
    }

    CallbackErrorLimiter getErrorLimiter() {
        return errorLimiter;
    }

    private boolean hasAny(EventKind kind) {
        if (!globalListeners.get(kind).isEmpty()) return true;
        for (List<ListenerEntry> list : plantListeners.get(kind).values()) {
            if (!list.isEmpty()) return true;
        }
        return false;
    }

    private List<ListenerEntry> collectListeners(EventKind kind, @Nullable String plantId) {
        List<ListenerEntry> globals = globalListeners.get(kind);
        List<ListenerEntry> locals = plantId == null ? Collections.emptyList()
                : plantListeners.get(kind).getOrDefault(plantId, Collections.emptyList());
        if (globals.isEmpty() && locals.isEmpty()) {
            return Collections.emptyList();
        }
        List<ListenerEntry> combined = new ArrayList<>(globals.size() + locals.size());
        combined.addAll(globals);
        combined.addAll(locals);
        return combined;
    }

    @Override
    public boolean hasAnyPlantListeners() {
        return hasAny(EventKind.PLANT);
    }

    @Override
    public boolean hasAnyInteractListeners() {
        return hasAny(EventKind.INTERACT);
    }

    @Override
    public boolean hasAnyFertilizeListeners() {
        return hasAny(EventKind.FERTILIZE);
    }

    @Override
    public boolean hasAnyGrowthListeners() {
        return hasAny(EventKind.GROWTH_CHECK);
    }

    @Override
    public boolean hasAnyGrownListeners() {
        return hasAny(EventKind.GROWN);
    }

    @Override
    public boolean hasAnyHarvestListeners() {
        return hasAny(EventKind.HARVEST_PREPARE) || hasAny(EventKind.HARVESTED);
    }

    @Override
    public boolean hasAnyRemoveListeners() {
        return hasAny(EventKind.REMOVE);
    }

    @Override
    public CropScriptHooks.PlantResult onPlant(TileEntityCrop crop, AgriSeed seed, CropPlantSource source,
                                               @Nullable EntityPlayer player, @Nullable ItemStack seedStack,
                                               @Nullable CropInstanceState initialState, int initialStage) {
        List<ListenerEntry> listeners = collectListeners(EventKind.PLANT, seed.getPlant().getId());
        if (listeners.isEmpty()) {
            return new CropScriptHooks.PlantResult(false, initialState, initialStage);
        }
        CropInstanceState committedState = initialState == null ? new CropInstanceState() : initialState.copy();
        int committedStage = initialStage;
        boolean canceled = false;

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropContext ctx = new CropContext(crop, seed, draftState, committedStage, true);
            CropPlantEvent event = new CropPlantEvent(ctx, source, player, seedStack, canceled);
            try {
                ((CropPlantHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
                canceled = event.isCanceled();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onPlant", entry.origin, t);
            }
        }
        return new CropScriptHooks.PlantResult(canceled, committedState.isEmpty() ? null : committedState, committedStage);
    }

    @Override
    public boolean onInteract(TileEntityCrop crop, EntityPlayer player, EnumHand hand, ItemStack heldItem) {
        if (!crop.hasSeed()) return false;
        List<ListenerEntry> listeners = collectListeners(EventKind.INTERACT, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) return false;

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = crop.getGrowthStage();
        boolean canceled = false;
        int consumeCount = 0;
        boolean consumeIgnoreCreative = false;

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropContext ctx = new CropContext(crop, null, draftState, committedStage, true);
            CropInteractEvent event = new CropInteractEvent(ctx, player, hand, heldItem,
                    canceled, consumeCount, consumeIgnoreCreative);
            try {
                ((CropInteractHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
                canceled = event.isCanceled();
                consumeCount = event.getConsumeCount();
                consumeIgnoreCreative = event.isConsumeIgnoreCreative();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onInteract", entry.origin, t);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
        if (consumeCount > 0 && heldItem != null && !heldItem.isEmpty()
                && (consumeIgnoreCreative || !player.isCreative())) {
            heldItem.shrink(Math.min(consumeCount, heldItem.getCount()));
        }
        return canceled;
    }

    @Override
    public CropScriptHooks.FertilizeResult onFertilize(TileEntityCrop crop, IAgriFertilizer fertilizer,
                                                       @Nullable EntityPlayer player,
                                                       @Nullable ItemStack fertilizerStack,
                                                       @Nullable String fertilizerId,
                                                       boolean defaultAllowed) {
        if (!crop.hasSeed()) {
            return new CropScriptHooks.FertilizeResult(false, defaultAllowed, true, false);
        }
        List<ListenerEntry> listeners = collectListeners(EventKind.FERTILIZE, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) {
            return new CropScriptHooks.FertilizeResult(false, defaultAllowed, true, false);
        }

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = crop.getGrowthStage();
        boolean allowed = defaultAllowed;
        boolean consumeItem = true;
        boolean skipDefaultGrowth = false;
        boolean canceled = false;

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropContext ctx = new CropContext(crop, null, draftState, committedStage, true);
            CropFertilizeEvent event = new CropFertilizeEvent(ctx, player, fertilizerStack, fertilizerId,
                    fertilizer != null && fertilizer.canTriggerMutation(),
                    allowed, consumeItem, skipDefaultGrowth, canceled);
            try {
                ((CropFertilizeHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
                allowed = event.isAllowed();
                consumeItem = event.isConsumeItem();
                skipDefaultGrowth = event.isSkipDefaultGrowth();
                canceled = event.isCanceled();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onFertilize", entry.origin, t);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
        return new CropScriptHooks.FertilizeResult(canceled, allowed, consumeItem, skipDefaultGrowth);
    }

    @Override
    public CropScriptHooks.GrowthCheckResult onGrowthCheck(TileEntityCrop crop, CropGrowthSource source,
                                                           @Nullable EntityPlayer player, boolean baseFertile) {
        if (!crop.hasSeed()) {
            return new CropScriptHooks.GrowthCheckResult(false, baseFertile, 1, null);
        }
        List<ListenerEntry> listeners = collectListeners(EventKind.GROWTH_CHECK, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) {
            return new CropScriptHooks.GrowthCheckResult(false, baseFertile, 1, null);
        }

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = crop.getGrowthStage();
        CropModifierStore committedTemp = new CropModifierStore();
        boolean fertile = baseFertile;
        int growthStep = 1;
        boolean canceled = false;

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropModifierStore draftTemp = committedTemp.copy();
            CropContext ctx = new CropContext(crop, null, draftState, committedStage, true);
            CropGrowthCheckEvent event = new CropGrowthCheckEvent(ctx, source, player,
                    baseFertile, fertile, growthStep, draftTemp, canceled);
            try {
                ((CropGrowthCheckHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
                committedTemp = draftTemp;
                fertile = event.isFertile();
                growthStep = event.getGrowthStep();
                canceled = event.isCanceled();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onGrowthCheck", entry.origin, t);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
        return new CropScriptHooks.GrowthCheckResult(canceled, fertile, growthStep,
                committedTemp.isEmpty() ? null : committedTemp);
    }

    @Override
    public void onGrown(TileEntityCrop crop, CropGrowthSource source, @Nullable EntityPlayer player,
                        int fromStage, int toStage, boolean becameMature) {
        if (!crop.hasSeed()) return;
        List<ListenerEntry> listeners = collectListeners(EventKind.GROWN, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) return;

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = toStage;
        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropContext context = new CropContext(crop, null, draftState, committedStage, true);
            CropGrownEvent event = new CropGrownEvent(context, source, player, fromStage, toStage, becameMature);
            try {
                ((CropGrownHandler) entry.handler).handle(event);
                committedStage = context.getStage();
                committedState = draftState;
            } catch (Throwable failure) {
                errorLimiter.report(entry.scope, "onGrown", entry.origin, failure);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
    }

    @Override
    public CropScriptHooks.HarvestPrepareResult onHarvestPrepare(TileEntityCrop crop, CropHarvestSource source,
                                                                 @Nullable EntityPlayer player) {
        if (!crop.hasSeed()) {
            return CropScriptHooks.HarvestPrepareResult.DEFAULT;
        }
        List<ListenerEntry> listeners = collectListeners(EventKind.HARVEST_PREPARE, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) {
            return CropScriptHooks.HarvestPrepareResult.DEFAULT;
        }

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = crop.getGrowthStage();
        CropModifierStore committedTemp = new CropModifierStore();
        int resetStage = 0;
        List<ItemStack> committedExtras = new ArrayList<>();
        boolean canceled = false;

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropModifierStore draftTemp = committedTemp.copy();
            List<ItemStack> draftExtras = copyStacks(committedExtras);
            CropContext ctx = new CropContext(crop, null, draftState, committedStage, true);
            CropHarvestPrepareEvent event = new CropHarvestPrepareEvent(ctx, source, player,
                    draftTemp, resetStage, draftExtras, canceled);
            try {
                ((CropHarvestPrepareHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
                committedTemp = draftTemp;
                resetStage = event.getResetStage();
                committedExtras = event.getExtraDropStacks();
                canceled = event.isCanceled();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onHarvestPrepare", entry.origin, t);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
        return new CropScriptHooks.HarvestPrepareResult(canceled, resetStage,
                committedTemp.isEmpty() ? null : committedTemp, committedExtras);
    }

    @Override
    public void onHarvested(TileEntityCrop crop, CropHarvestSource source, @Nullable EntityPlayer player,
                            List<ItemStack> drops, int resetStage) {
        if (!crop.hasSeed()) return;
        List<ListenerEntry> listeners = collectListeners(EventKind.HARVESTED, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) return;

        CropInstanceState committedState = crop.snapshotScriptState();
        int committedStage = crop.getGrowthStage();
        List<ItemStack> snapshotDrops = copyStacks(drops);

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropContext ctx = new CropContext(crop, null, draftState, committedStage, true);
            CropHarvestedEvent event = new CropHarvestedEvent(ctx, source, player, snapshotDrops, resetStage);
            try {
                ((CropHarvestedHandler) entry.handler).handle(event);
                committedState = draftState;
                committedStage = ctx.getStage();
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onHarvested", entry.origin, t);
            }
        }

        crop.commitScriptStateAndStage(committedState, committedStage);
    }

    @Override
    public CropScriptHooks.RemoveResult onRemove(TileEntityCrop crop, CropRemoveReason reason,
                                                 @Nullable EntityPlayer player) {
        if (!crop.hasSeed()) {
            return CropScriptHooks.RemoveResult.EMPTY;
        }
        List<ListenerEntry> listeners = collectListeners(EventKind.REMOVE, crop.getSeed().getPlant().getId());
        if (listeners.isEmpty()) {
            return CropScriptHooks.RemoveResult.EMPTY;
        }

        CropInstanceState committedState = crop.snapshotScriptState();
        CropModifierStore committedTemp = new CropModifierStore();
        NBTTagCompound committedSeedNbt = new NBTTagCompound();

        for (ListenerEntry entry : listeners) {
            CropInstanceState draftState = committedState.copy();
            CropModifierStore draftTemp = committedTemp.copy();
            NBTTagCompound draftSeedNbt = committedSeedNbt.copy();
            CropContext ctx = new CropContext(crop, null, draftState, crop.getGrowthStage(), false);
            CropRemoveEvent event = new CropRemoveEvent(ctx, reason, player, draftTemp, draftSeedNbt);
            try {
                ((CropRemoveHandler) entry.handler).handle(event);
                committedState = draftState;
                committedTemp = draftTemp;
                committedSeedNbt = draftSeedNbt;
            } catch (Throwable t) {
                errorLimiter.report(entry.scope, "onRemove", entry.origin, t);
            }
        }

        crop.commitScriptState(committedState);
        return new CropScriptHooks.RemoveResult(
                committedTemp.isEmpty() ? null : committedTemp,
                committedSeedNbt.isEmpty() ? null : committedSeedNbt);
    }

    @Override
    public boolean shouldKeepDataOnTrowel(String plantId, boolean globalDefault) {
        Boolean override = keepDataOnTrowel.get(plantId);
        return override != null ? override : globalDefault;
    }

    private static List<ItemStack> copyStacks(List<ItemStack> stacks) {
        List<ItemStack> copies = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                copies.add(stack.copy());
            }
        }
        return copies;
    }
}
