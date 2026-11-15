package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.registry.AgriSoils;
import crafttweaker.runtime.ScriptLoader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SoilScriptRegistry {
    public static final SoilScriptRegistry INSTANCE = new SoilScriptRegistry(ScriptTransactionCoordinator.GLOBAL);
    private final ScriptTransactionCoordinator coordinator;

    SoilScriptRegistry() { this(new ScriptTransactionCoordinator()); }
    SoilScriptRegistry(ScriptTransactionCoordinator coordinator) { this.coordinator = coordinator; }

    void begin(ScriptLoader loader, boolean syntax) { coordinator.begin(loader, syntax); }
    void error() { coordinator.error(); }
    void finish(ScriptLoader loader, boolean successful) { coordinator.finish(loader, successful); }
    void abort(ScriptLoader loader) { coordinator.abort(loader); }
    boolean submit(SoilPatch patch) { return coordinator.submit(patch, patch.id); }

    public static void applyToRawSoils() { INSTANCE.applyToRawSoils(false); }
    public static void applyToRawSoils(boolean close) { INSTANCE.apply(AgriCore.getSoils(), close); }

    void apply(AgriSoils registry, boolean close) {
        if (!coordinator.isAccepting()) return;
        Map<String, AgriSoil> soils = new LinkedHashMap<>();
        for (AgriSoil soil : registry.getAll()) soils.put(soil.getId(), soil);
        List<SoilPatch> patches = coordinator.take(SoilPatch.class);
        int accepted = 0;
        for (SoilPatch patch : patches) {
            AgriSoil existing = soils.get(patch.id);
            if (!patch.create && existing == null) { log("Cannot modify missing soil: " + patch.id + origin(patch)); continue; }
            try {
                SoilData candidate = patch.apply(patch.create ? SoilData.defaults(patch.id) : SoilData.from(existing));
                if (candidate.variants.isEmpty()) throw new IllegalArgumentException("Soil must contain at least one variant");
                AgriSoil soil = candidate.toSoil();
                if (soil.isEnabled() && !soil.validate()) throw new IllegalArgumentException("Soil validation failed");
                soils.put(patch.id, soil);
                accepted++;
            } catch (RuntimeException e) {
                log("Skipped invalid soil " + patch.id + origin(patch) + "; preserving previous value: " + e.getMessage());
            }
        }
        soils.values().forEach(registry::replaceSoil);
        AgriCore.getLogger("agricraft-zenscript").info("Applied {0} of {1} soil script operations.", accepted, patches.size());
        if (close) coordinator.close();
    }

    static void log(String message) { ScriptTransactionCoordinator.log(message); }
    private static String origin(SoilPatch patch) { return patch.origin == null ? "" : " (" + patch.origin + ")"; }
}
