package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.adapter.IAgriAdapterizer;
import com.infinityraider.agricraft.api.v1.fertilizer.IAgriFertilizer;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import crafttweaker.runtime.ScriptLoader;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class FertilizerScriptRegistry {
    public static final FertilizerScriptRegistry INSTANCE = new FertilizerScriptRegistry(ScriptTransactionCoordinator.GLOBAL);
    private static final Map<String, ScriptedFertilizer> REGISTERED = new LinkedHashMap<>();
    private final ScriptTransactionCoordinator coordinator;

    FertilizerScriptRegistry() { this(new ScriptTransactionCoordinator()); }
    FertilizerScriptRegistry(ScriptTransactionCoordinator coordinator) { this.coordinator = coordinator; }

    void begin(ScriptLoader loader, boolean syntax) { coordinator.begin(loader, syntax); }
    void error() { coordinator.error(); }
    void finish(ScriptLoader loader, boolean successful) { coordinator.finish(loader, successful); }
    void abort(ScriptLoader loader) { coordinator.abort(loader); }
    boolean submit(FertilizerPatch patch) { return coordinator.submit(patch, patch.id); }

    void apply(boolean close) {
        if (!coordinator.isAccepting()) return;
        List<FertilizerPatch> patches = coordinator.take(FertilizerPatch.class);
        IAgriAdapterizer<IAgriFertilizer> registry = AgriApi.getFertilizerRegistry();
        int accepted = 0;
        for (FertilizerPatch patch : patches) {
            try {
                Optional<FuzzyStack> matcher = Optional.ofNullable(patch.item.resolve().toStack(FuzzyStack.class).orElse(null));
                if (!matcher.isPresent()) throw new IllegalArgumentException("Unable to resolve fertilizer item");
                ScriptedFertilizer fertilizer = new ScriptedFertilizer(patch.id, matcher.get(),
                        patch.canTriggerMutation, patch.consume, patch.particle);
                ScriptedFertilizer previous = REGISTERED.get(patch.id);
                if (previous != null) registry.unregisterAdapter(previous);
                boolean overlap = registry.hasAdapter(matcher.get().toStack())
                        || REGISTERED.values().stream().anyMatch(existing -> existing.matches(fertilizer));
                registry.registerAdapter(fertilizer);
                REGISTERED.put(patch.id, fertilizer);
                if (overlap) log("Fertilizer " + patch.id + " overlaps an earlier scripted fertilizer; later registration has priority.");
                accepted++;
            } catch (RuntimeException e) {
                log("Skipped invalid fertilizer " + patch.id + origin(patch) + "; " + e.getMessage());
            }
        }
        AgriCore.getLogger("agricraft-zenscript").info("Applied {0} of {1} fertilizer script operations.", accepted, patches.size());
        if (close) coordinator.close();
    }

    static void unregisterScripted(String id) {
        ScriptedFertilizer fertilizer = REGISTERED.remove(id);
        if (fertilizer != null) AgriApi.getFertilizerRegistry().unregisterAdapter(fertilizer);
    }

    static void log(String message) { ScriptTransactionCoordinator.log(message); }
    private static String origin(FertilizerPatch patch) { return patch.origin == null ? "" : " (" + patch.origin + ")"; }
}
