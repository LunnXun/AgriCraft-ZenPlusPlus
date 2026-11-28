package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.PlantProductModifier")
@ZenDoc("Sub-builder for editing or removing an existing harvest product on a PlantBuilder. Return to the parent builder with .build().")
public final class PlantProductModifier {
    private final PlantBuilder builder;
    private String id;
    private boolean idUpdated;
    private Double chance;
    private Integer min;
    private Integer max;
    private Boolean required;
    private boolean remove;

    PlantProductModifier(PlantBuilder builder) {
        this.builder = builder;
    }

    @ZenMethod
    @ZenDoc("Sets or updates the matched product's id (must match [a-z0-9_.-]+).")
    public PlantProductModifier id(String value) {
        if (!canEdit()) return this;
        if (builder.validProductId(value)) {
            this.id = value;
            this.idUpdated = true;
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Updates the matched product's drop probability (0.0 to 1.0).")
    public PlantProductModifier setChance(double value) {
        if (!canEdit()) return this;
        if (builder.validChance(value)) {
            this.chance = value;
        }
        return this;
    }

    @ZenMethod
    @ZenDoc("Updates the matched product's drop count range (1 <= min <= max).")
    public PlantProductModifier amount(int min, int max) {
        if (!canEdit()) return this;
        if (min < 1 || max < min) {
            builder.invalid("Product amount range must satisfy 1 <= min <= max");
            return this;
        }
        this.min = min;
        this.max = max;
        return this;
    }

    @ZenMethod
    @ZenDoc("Updates whether the matched product is required.")
    public PlantProductModifier required(boolean value) {
        if (!canEdit()) return this;
        this.required = value;
        return this;
    }

    @ZenMethod
    @ZenDoc("Marks the matched product for removal. Cannot be combined with other product edits.")
    public PlantProductModifier remove() {
        if (!builder.open()) return this;
        if (remove) {
            builder.invalid("Product modifier has already been marked for removal");
            return this;
        }
        if (hasEdits()) {
            builder.invalid("Cannot combine remove() with other product edits");
            return this;
        }
        this.remove = true;
        return this;
    }

    @ZenMethod
    @ZenDoc("Finishes editing this product and returns the parent PlantBuilder.")
    public PlantBuilder build() {
        return builder;
    }

    void applyAt(List<AgriProduct> products, int index) {
        if (index < 0 || index >= products.size()) {
            throw new IllegalArgumentException("Product index out of range: " + index + " (size: " + products.size() + ")");
        }
        applyTo(products, index);
    }

    void applyById(List<AgriProduct> products, String targetId) {
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            if (targetId.equals(products.get(i).getId())) {
                matches.add(i);
            }
        }
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("No product found with id: " + targetId);
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Multiple products match id '" + targetId
                    + "' at indices " + matches + "; use productAt(index)");
        }
        applyTo(products, matches.get(0));
    }

    void applyByStack(List<AgriProduct> products, AgriStack query) {
        List<Integer> matches = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            if (matches(query, products.get(i))) {
                matches.add(i);
            }
        }
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("No product matches " + describeStack(query));
        }
        if (matches.size() > 1) {
            throw new IllegalArgumentException("Multiple products match " + describeStack(query)
                    + " at indices " + matches
                    + "; use productAt(index), productById(id), or a more specific PlantStack");
        }
        applyTo(products, matches.get(0));
    }

    private void applyTo(List<AgriProduct> products, int index) {
        if (remove) {
            products.remove(index);
            return;
        }
        AgriProduct current = products.get(index);
        String nextId = idUpdated ? id : current.getId();
        int nextMin = min != null ? min : current.getMin();
        int nextMax = max != null ? max : current.getMax();
        double nextChance = chance != null ? chance : current.getChance();
        boolean nextRequired = required != null ? required : current.isRequired();
        products.set(index, current.copyWith(nextId, nextMin, nextMax, nextChance, nextRequired));
    }

    private boolean canEdit() {
        if (!builder.open()) return false;
        if (remove) {
            builder.invalid("Cannot edit a product already marked for removal");
            return false;
        }
        return true;
    }

    private boolean hasEdits() {
        return idUpdated || chance != null || min != null || max != null || required != null;
    }

    static boolean matches(AgriStack query, AgriProduct candidate) {
        if (!Objects.equals(query.getItem(), candidate.getItem())) {
            return false;
        }
        if (!query.isIgnoreMeta() && !candidate.isIgnoreMeta() && query.getMeta() != candidate.getMeta()) {
            return false;
        }
        return tagsEqual(query.getTags(), query.getIgnoreTags(), candidate.getTags(), candidate.getIgnoreTags());
    }

    private static boolean tagsEqual(String queryTags, List<String> queryIgnore,
                                     String candidateTags, List<String> candidateIgnore) {
        boolean ignoreAll = containsWildcard(queryIgnore) || containsWildcard(candidateIgnore);
        if (ignoreAll) {
            return true;
        }
        try {
            NBTTagCompound queryNbt = stripTags(parseTag(queryTags), queryIgnore, candidateIgnore);
            NBTTagCompound candidateNbt = stripTags(parseTag(candidateTags), queryIgnore, candidateIgnore);
            return queryNbt.equals(candidateNbt);
        } catch (NBTException e) {
            return normalizeRawTag(queryTags).equals(normalizeRawTag(candidateTags));
        }
    }

    private static boolean containsWildcard(List<String> keys) {
        return keys != null && keys.contains("*");
    }

    private static NBTTagCompound parseTag(String raw) throws NBTException {
        String trimmed = normalizeRawTag(raw);
        if (trimmed.isEmpty()) {
            return new NBTTagCompound();
        }
        return JsonToNBT.getTagFromJson(trimmed);
    }

    private static NBTTagCompound stripTags(NBTTagCompound source, List<String> ignoredA, List<String> ignoredB) {
        NBTTagCompound copy = source.copy();
        if (ignoredA != null) {
            for (String key : ignoredA) {
                copy.removeTag(key);
            }
        }
        if (ignoredB != null) {
            for (String key : ignoredB) {
                copy.removeTag(key);
            }
        }
        return copy;
    }

    private static String normalizeRawTag(String raw) {
        return raw == null ? "" : raw.trim();
    }

    private static String describeStack(AgriStack query) {
        String item = query.getItem();
        if (item != null && item.startsWith("oredict:")) {
            return item;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(item).append(':').append(query.isIgnoreMeta() ? "*" : query.getMeta());
        String tags = normalizeRawTag(query.getTags());
        if (!tags.isEmpty()) {
            sb.append(' ').append(tags);
        }
        return sb.toString();
    }
}
