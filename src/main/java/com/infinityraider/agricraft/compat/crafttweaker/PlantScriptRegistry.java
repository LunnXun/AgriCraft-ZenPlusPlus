package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriCondition;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.registry.AgriPlants;
import crafttweaker.runtime.ScriptLoader;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PlantScriptRegistry {
    public static final PlantScriptRegistry INSTANCE = new PlantScriptRegistry(
            ScriptTransactionCoordinator.GLOBAL, CropEventRegistry.INSTANCE);

    private final ScriptTransactionCoordinator coordinator;
    private final CropEventRegistry eventRegistry;

    PlantScriptRegistry() {
        this(new ScriptTransactionCoordinator());
    }

    PlantScriptRegistry(ScriptTransactionCoordinator coordinator) {
        this(coordinator, new CropEventRegistry(coordinator));
    }

    PlantScriptRegistry(ScriptTransactionCoordinator coordinator, CropEventRegistry eventRegistry) {
        this.coordinator = coordinator;
        this.eventRegistry = eventRegistry;
    }

    CropEventRegistry getEventRegistry() {
        return eventRegistry;
    }

    void begin(ScriptLoader loader, boolean syntax) {
        coordinator.begin(loader, syntax);
    }

    void error() {
        coordinator.error();
    }

    void finish(ScriptLoader loader, boolean successful) {
        coordinator.finish(loader, successful);
    }

    void abort(ScriptLoader loader) {
        coordinator.abort(loader);
    }

    boolean submit(PlantPatch patch) {
        return coordinator.submit(patch, patch.id);
    }

    public static void applyToRawPlants() {
        INSTANCE.apply(AgriCore.getPlants(), true);
    }

    void apply(AgriPlants registry) {
        apply(registry, true);
    }

    void apply(AgriPlants registry, boolean close) {
        if (!coordinator.isAccepting()) return;
        Map<String, AgriPlant> plants = new LinkedHashMap<>();
        for (AgriPlant plant : registry.getAll()) plants.put(plant.getId(), plant);
        List<PlantPatch> committed = coordinator.take(PlantPatch.class);
        int accepted = 0;
        for (PlantPatch patch : committed) {
            AgriPlant existing = plants.get(patch.id);
            if (!patch.create && existing == null) {
                log("Cannot modify missing plant: " + patch.id + origin(patch));
                continue;
            }
            try {
                PlantData source = patch.create ? PlantData.defaults(patch.id) : PlantData.from(existing);
                AgriPlant candidate = patch.apply(source).toPlant();
                validate(candidate, patch);
                plants.put(patch.id, candidate);
                eventRegistry.registerPlantPatch(patch.id, patch.create, patch.eventListeners, patch.keepDataOnTrowel);
                accepted++;
            } catch (RuntimeException e) {
                log("Skipped invalid plant " + patch.id + origin(patch)
                        + "; preserving previous value: " + e.getMessage());
            }
        }
        plants.values().forEach(registry::replacePlant);
        AgriCore.getLogger("agricraft-zenscript").info("Applied {0} of {1} plant script operations.",
                accepted, committed.size());
        if (close) coordinator.close();
    }

    private void validate(AgriPlant plant, PlantPatch patch) {
        if (!plant.isEnabled()) return;
        if (plant.getTier() < 0) throw new IllegalArgumentException("Tier must be non-negative");
        int stages = plant.getGrowthStages();
        if (stages < AgriPlant.MIN_GROWTH_STAGES || stages > AgriPlant.MAX_GROWTH_STAGES) {
            throw new IllegalArgumentException("Growth stages must be between "
                    + AgriPlant.MIN_GROWTH_STAGES + " and " + AgriPlant.MAX_GROWTH_STAGES);
        }
        double[] chances = {plant.getGrowthChance(), plant.getGrowthBonus(), plant.getSpreadChance(),
                plant.getSpawnChance(), plant.getGrassDropChance(), plant.getSeedDropChance(), plant.getSeedDropBonus()};
        for (double chance : chances) {
            if (!Double.isFinite(chance) || chance < 0 || chance > 1) {
                throw new IllegalArgumentException("Probability must be between 0 and 1");
            }
        }
        int minLight = plant.getRequirement().getMinLight(), maxLight = plant.getRequirement().getMaxLight();
        if (minLight < 0 || maxLight > 16 || minLight > maxLight) {
            throw new IllegalArgumentException("Light range must satisfy 0 <= min <= max <= 16");
        }
        for (String soil : patch.explicitSoils) {
            if (!AgriCore.getSoils().hasSoil(soil)) throw new IllegalArgumentException("Unknown soil: " + soil);
        }
        for (AgriCondition condition : plant.getRequirement().getConditions()) {
            long width = Math.abs((long) condition.getMaxX() - condition.getMinX()) + 1;
            long height = Math.abs((long) condition.getMaxY() - condition.getMinY()) + 1;
            long depth = Math.abs((long) condition.getMaxZ() - condition.getMinZ()) + 1;
            if (width > Integer.MAX_VALUE || height > Integer.MAX_VALUE / width
                    || depth > Integer.MAX_VALUE / (width * height)
                    || condition.getAmount() < 1 || condition.getAmount() > width * height * depth) {
                throw new IllegalArgumentException("Invalid condition amount or range");
            }
        }
        Set<String> productIds = new HashSet<>();
        for (AgriProduct product : plant.getProducts().getAll()) {
            if (product.getId() != null) {
                if (!AgriProduct.isValidId(product.getId())) {
                    throw new IllegalArgumentException("Invalid product id: " + product.getId());
                }
                if (!productIds.add(product.getId())) {
                    throw new IllegalArgumentException("Duplicate product id: " + product.getId());
                }
            }
            if (!Double.isFinite(product.getChance()) || product.getChance() < 0 || product.getChance() > 1) {
                throw new IllegalArgumentException("Invalid product probability");
            }
        }
        for (com.agricraft.agricore.plant.AgriStack seed : plant.getSeedItems()) {
            if (!seed.validate()) throw new IllegalArgumentException("Invalid seed: " + seed.getItem());
        }
        // Validation removes optional dependencies, so it must run only on an isolated candidate.
        if (!plant.validate()) throw new IllegalArgumentException("Plant validation failed");
    }

    static void log(String message) { ScriptTransactionCoordinator.log(message); }

    private static String origin(PlantPatch patch) {
        return patch.origin == null ? "" : " (" + patch.origin + ")";
    }

}
