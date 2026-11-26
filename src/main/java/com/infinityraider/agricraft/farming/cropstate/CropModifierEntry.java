package com.infinityraider.agricraft.farming.cropstate;

import java.util.Objects;
import net.minecraft.nbt.NBTTagCompound;

public final class CropModifierEntry {
    private final String name;
    private final CropModifierOp op;
    private final double value;
    private final int priority;
    private final long order;

    public CropModifierEntry(String name, CropModifierOp op, double value, int priority, long order) {
        this.name = Objects.requireNonNull(name, "name");
        this.op = Objects.requireNonNull(op, "op");
        this.value = value;
        this.priority = priority;
        this.order = order;
    }

    public String getName() {
        return name;
    }

    public CropModifierOp getOp() {
        return op;
    }

    public double getValue() {
        return value;
    }

    public int getPriority() {
        return priority;
    }

    public long getOrder() {
        return order;
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("name", name);
        tag.setString("op", op.name());
        tag.setDouble("value", value);
        tag.setInteger("priority", priority);
        tag.setLong("order", order);
        return tag;
    }

    public static CropModifierEntry readFromNBT(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("name") || !tag.hasKey("op")) {
            return null;
        }
        String name = tag.getString("name");
        if (name.trim().isEmpty()) {
            return null;
        }
        try {
            CropModifierOp op = CropModifierOp.valueOf(tag.getString("op"));
            double value = tag.getDouble("value");
            if (!Double.isFinite(value)) {
                return null;
            }
            int priority = tag.getInteger("priority");
            long order = tag.getLong("order");
            return new CropModifierEntry(name, op, value, priority, order);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CropModifierEntry)) return false;
        CropModifierEntry that = (CropModifierEntry) o;
        return Double.compare(that.value, value) == 0
                && priority == that.priority
                && order == that.order
                && name.equals(that.name)
                && op == that.op;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, op, value, priority, order);
    }
}
