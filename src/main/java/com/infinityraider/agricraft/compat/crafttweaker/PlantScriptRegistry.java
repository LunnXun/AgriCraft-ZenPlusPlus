package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriCondition;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.registry.AgriPlants;
import crafttweaker.CraftTweakerAPI;
import crafttweaker.runtime.ScriptLoader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PlantScriptRegistry {
    public static final PlantScriptRegistry INSTANCE = new PlantScriptRegistry();

    private final Deque<Transaction> transactions = new ArrayDeque<>();
    private final List<PlantPatch> committed = new ArrayList<>();
    private boolean accepting = true;

    PlantScriptRegistry() {
    }

    void begin(ScriptLoader loader, boolean syntax) {
        transactions.push(new Transaction(loader, syntax));
    }

    void error() {
        if (!transactions.isEmpty()) transactions.peek().errors = true;
    }

    void finish(ScriptLoader loader, boolean successful) {
        Transaction transaction = remove(loader);
        if (transaction != null && accepting && successful && !transaction.syntax && !transaction.errors) {
            committed.addAll(transaction.operations);
        } else if (transaction != null && !transaction.syntax && !transaction.operations.isEmpty()) {
            log("Discarded plant definitions from failed loader " + loader.getMainName());
        }
    }

    void abort(ScriptLoader loader) {
        remove(loader);
    }

    boolean submit(PlantPatch patch) {
        if (!accepting) {
            log("Ignoring plant definition after startup registration: " + patch.id);
            return false;
        }
        if (transactions.isEmpty()) {
            log("Ignoring plant definition outside a CraftTweaker loader: " + patch.id);
            return false;
        }
        Transaction transaction = transactions.peek();
        if (transaction.syntax) return false;
        transaction.operations.add(patch);
        return true;
    }

    public static void applyToRawPlants() {
        INSTANCE.apply(AgriCore.getPlants());
    }

    void apply(AgriPlants registry) {
        if (!accepting) return;
        accepting = false;
        transactions.clear();
        Map<String, AgriPlant> plants = new LinkedHashMap<>();
        for (AgriPlant plant : registry.getAll()) plants.put(plant.getId(), plant);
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
                accepted++;
            } catch (RuntimeException e) {
                log("Skipped invalid plant " + patch.id + origin(patch)
                        + "; preserving previous value: " + e.getMessage());
            }
        }
        plants.values().forEach(registry::replacePlant);
        AgriCore.getLogger("agricraft-zenscript").info("Applied {0} of {1} plant script operations.",
                accepted, committed.size());
        committed.clear();
    }

    private void validate(AgriPlant plant, PlantPatch patch) {
        if (!plant.isEnabled()) return;
        if (plant.getTier() < 0) throw new IllegalArgumentException("Tier must be non-negative");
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
        for (AgriProduct product : plant.getProducts().getAll()) {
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

    static void log(String message) {
        AgriCore.getLogger("agricraft-zenscript").warn(message);
        CraftTweakerAPI.logWarning("[AgriCraft] " + message);
    }

    private static String origin(PlantPatch patch) {
        return patch.origin == null ? "" : " (" + patch.origin + ")";
    }

    private Transaction remove(ScriptLoader loader) {
        for (java.util.Iterator<Transaction> iterator = transactions.iterator(); iterator.hasNext();) {
            Transaction transaction = iterator.next();
            if (transaction.loader == loader) {
                iterator.remove();
                return transaction;
            }
        }
        return null;
    }

    private static final class Transaction {
        final ScriptLoader loader;
        final boolean syntax;
        final List<PlantPatch> operations = new ArrayList<>();
        boolean errors;

        Transaction(ScriptLoader loader, boolean syntax) {
            this.loader = loader;
            this.syntax = syntax;
        }
    }
}
