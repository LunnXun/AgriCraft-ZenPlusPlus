package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriMutation;
import com.agricraft.agricore.registry.AgriMutations;
import crafttweaker.runtime.ScriptLoader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MutationScriptRegistry {
    public static final MutationScriptRegistry INSTANCE = new MutationScriptRegistry(ScriptTransactionCoordinator.GLOBAL);
    private final ScriptTransactionCoordinator coordinator;

    MutationScriptRegistry() { this(new ScriptTransactionCoordinator()); }
    MutationScriptRegistry(ScriptTransactionCoordinator coordinator) { this.coordinator = coordinator; }

    void begin(ScriptLoader loader, boolean syntax) { coordinator.begin(loader, syntax); }
    void error() { coordinator.error(); }
    void finish(ScriptLoader loader, boolean successful) { coordinator.finish(loader, successful); }
    void abort(ScriptLoader loader) { coordinator.abort(loader); }
    boolean submit(MutationPatch patch) { return coordinator.submit(patch, patch.id); }

    void apply(AgriMutations registry, boolean close) {
        if (!coordinator.isAccepting()) return;
        Map<String, AgriMutation> mutations = new LinkedHashMap<>();
        for (AgriMutation mutation : registry.getAll()) mutations.put(mutation.getId(), mutation);
        List<MutationPatch> patches = coordinator.take(MutationPatch.class);
        int accepted = 0;
        for (MutationPatch patch : patches) {
            AgriMutation existing = mutations.get(patch.id);
            if (!patch.create && existing == null) { log("Cannot modify missing mutation: " + patch.id + origin(patch)); continue; }
            try {
                MutationData data = patch.apply(patch.create ? MutationData.defaults(patch.id) : MutationData.from(existing));
                if (data.child == null || data.parent1 == null || data.parent2 == null
                        || data.child.trim().isEmpty() || data.parent1.trim().isEmpty() || data.parent2.trim().isEmpty()) {
                    throw new IllegalArgumentException("Child and exactly two parents are required");
                }
                if (!Double.isFinite(data.chance) || data.chance < 0 || data.chance > 1) {
                    throw new IllegalArgumentException("Probability must be between 0 and 1");
                }
                AgriMutation mutation = data.toMutation();
                if (mutation.isEnabled() && !mutation.validate()) throw new IllegalArgumentException("Mutation validation failed");
                mutations.put(patch.id, mutation);
                accepted++;
            } catch (RuntimeException e) {
                log("Skipped invalid mutation " + patch.id + origin(patch) + "; preserving previous value: " + e.getMessage());
            }
        }
        mutations.values().forEach(registry::replaceMutation);
        AgriCore.getLogger("agricraft-zenscript").info("Applied {0} of {1} mutation script operations.", accepted, patches.size());
        if (close) coordinator.close();
    }

    static void log(String message) { ScriptTransactionCoordinator.log(message); }
    private static String origin(MutationPatch patch) { return patch.origin == null ? "" : " (" + patch.origin + ")"; }
}
