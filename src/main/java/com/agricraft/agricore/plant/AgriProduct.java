/*
 */
package com.agricraft.agricore.plant;

import com.agricraft.agricore.core.AgriCore;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 *
 * @author RlonRyan
 */
public class AgriProduct extends AgriStack {

    private final String id;

    private final int min;
    private final int max;

    private final double chance;

    private final boolean required;

    public AgriProduct() {
        super();
        this.id = null;
        this.min = 5;
        this.max = 5;
        this.chance = 0.99;
        this.required = true;
    }

    public AgriProduct(String item, int meta, int min, int max, double chance, boolean required, String... ignoreTags) {
        this(item, meta, min, max, chance, required, Arrays.asList(ignoreTags));
    }

    public AgriProduct(String item, int meta, int min, int max, double chance, boolean required, List<String> ignoreTags) {
        super(item, meta, false, false, "", ignoreTags);
        this.id = null;
        this.min = min;
        this.max = max;
        this.chance = chance;
        this.required = required;
    }

    public AgriProduct(AgriStack stack, int min, int max, double chance, boolean required) {
        this(stack, min, max, chance, required, null);
    }

    public AgriProduct(AgriStack stack, int min, int max, double chance, boolean required, String id) {
        super(stack.getItem(), stack.getMeta(), stack.isIgnoreMeta(), stack.isUseOreDict(),
                stack.getTags(), new java.util.ArrayList<>(stack.getIgnoreTags()));
        this.id = id;
        this.min = min;
        this.max = max;
        this.chance = chance;
        this.required = required;
    }

    public static boolean isValidId(String id) {
        return id != null && id.matches("[a-z0-9_.-]+");
    }

    @Override
    public boolean validate() {
        if (!super.validate()) {
            AgriCore.getCoreLogger().info("Invalid Product: Invalid Item: {0}!", item);
            return false;
        } else if (id != null && !isValidId(id)) {
            AgriCore.getCoreLogger().info("Invalid Product: Invalid Product Id: {0}!", id);
            return false;
        } else if (min < 1) {
            AgriCore.getCoreLogger().info("Invalid Product: Min Amount Less Than One!");
            return false;
        } else if (max < min) {
            AgriCore.getCoreLogger().info("Invalid Product: Min Amount Greater Than Max: {0} > {1}!", min, max);
            return false;
        } else {
            return true;
        }
    }

    public String getId() {
        return id;
    }

    public int getMin() {
        return min;
    }

    public int getMax() {
        return max;
    }

    public double getChance() {
        return chance;
    }

    public boolean isRequired() {
        return required;
    }

    public AgriProduct withId(String newId) {
        return copyWith(newId, min, max, chance, required);
    }

    public AgriProduct withChance(double newChance) {
        return copyWith(id, min, max, newChance, required);
    }

    public AgriProduct withAmount(int newMin, int newMax) {
        return copyWith(id, newMin, newMax, chance, required);
    }

    public AgriProduct withRequired(boolean newRequired) {
        return copyWith(id, min, max, chance, newRequired);
    }

    public AgriProduct copyWith(String newId, int newMin, int newMax, double newChance, boolean newRequired) {
        return new AgriProduct(this, newMin, newMax, newChance, newRequired, newId);
    }

    public boolean shouldDrop(final Random rand) {
        return chance > rand.nextDouble();
    }

    public int getAmount(final Random rand) {
        return min + rand.nextInt(max - min + 1);
    }

    public <T> Optional<T> toStack(Class<T> token, Random rand) {
        return this.toStack(token, this.getAmount(rand));
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append("\nProduct:");
        if (id != null) {
            sb.append("\n\t- Id: ").append(id);
        }
        sb.append("\n\t- ").append(super.toString().replaceAll("\n", "\n\t").trim());
        sb.append("\n\t- Min Amount: ").append(min);
        sb.append("\n\t- Max Amount: ").append(max);
        sb.append("\n\t- Probability: ").append(chance);
        return sb.toString();
    }

}
