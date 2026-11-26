package com.infinityraider.agricraft.farming.cropstate;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

public final class CropModifierStore {
    public static final String SCALAR_QUALIFIER = "";

    private final Map<SlotKey, Map<String, CropModifierEntry>> entries = new LinkedHashMap<>();
    private long nextOrder = 1L;

    public static String productIdQualifier(String productId) {
        if (productId == null || productId.trim().isEmpty()) {
            throw new IllegalArgumentException("Product id must not be empty");
        }
        return "id:" + productId;
    }

    public static String productIndexQualifier(int index) {
        if (index < 0) {
            throw new IllegalArgumentException("Product index must be non-negative: " + index);
        }
        return "idx:" + index;
    }

    public static void validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Modifier name must not be empty");
        }
    }

    public static void validateValue(CropModifierTarget target, CropModifierOp op, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Modifier value must be finite");
        }
        if (op == CropModifierOp.SET) {
            if (target == CropModifierTarget.GROWTH_CHANCE
                    || target == CropModifierTarget.PRODUCT_CHANCE
                    || target == CropModifierTarget.SEED_DROP_CHANCE) {
                if (value < 0.0 || value > 1.0) {
                    throw new IllegalArgumentException("Probability SET modifier must be between 0 and 1: " + value);
                }
            } else if (target == CropModifierTarget.HARVEST_TRIALS
                    || target == CropModifierTarget.PRODUCT_AMOUNT) {
                if (value < 0.0) {
                    throw new IllegalArgumentException("Amount/trials SET modifier must be non-negative: " + value);
                }
            }
        }
    }

    public void put(CropModifierTarget target, String qualifier, String name,
                    CropModifierOp op, double value, int priority) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(op, "op");
        validateName(name);
        validateValue(target, op, value);
        String keyName = name.trim();
        SlotKey slot = new SlotKey(target, qualifier == null ? SCALAR_QUALIFIER : qualifier);
        Map<String, CropModifierEntry> byName = entries.computeIfAbsent(slot, ignored -> new LinkedHashMap<>());
        byName.put(keyName, new CropModifierEntry(keyName, op, value, priority, nextOrder++));
    }

    public boolean remove(CropModifierTarget target, String qualifier, String name) {
        if (target == null || name == null) return false;
        SlotKey slot = new SlotKey(target, qualifier == null ? SCALAR_QUALIFIER : qualifier);
        Map<String, CropModifierEntry> byName = entries.get(slot);
        if (byName == null) return false;
        boolean removed = byName.remove(name.trim()) != null;
        if (byName.isEmpty()) {
            entries.remove(slot);
        }
        return removed;
    }

    public boolean removeAllByName(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        String keyName = name.trim();
        boolean removed = false;
        java.util.Iterator<Map.Entry<SlotKey, Map<String, CropModifierEntry>>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            Map<String, CropModifierEntry> byName = it.next().getValue();
            if (byName.remove(keyName) != null) {
                removed = true;
                if (byName.isEmpty()) {
                    it.remove();
                }
            }
        }
        return removed;
    }

    public boolean has(CropModifierTarget target, String qualifier, String name) {
        if (target == null || name == null) return false;
        SlotKey slot = new SlotKey(target, qualifier == null ? SCALAR_QUALIFIER : qualifier);
        Map<String, CropModifierEntry> byName = entries.get(slot);
        return byName != null && byName.containsKey(name.trim());
    }

    public void clearTarget(CropModifierTarget target, String qualifier) {
        if (target == null) return;
        entries.remove(new SlotKey(target, qualifier == null ? SCALAR_QUALIFIER : qualifier));
    }

    public void clear() {
        entries.clear();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public boolean hasAnyForTarget(CropModifierTarget target) {
        for (SlotKey key : entries.keySet()) {
            if (key.target == target) return true;
        }
        return false;
    }

    public Collection<CropModifierEntry> getEntries(CropModifierTarget target, String qualifier) {
        Map<String, CropModifierEntry> byName = entries.get(
                new SlotKey(target, qualifier == null ? SCALAR_QUALIFIER : qualifier));
        return byName == null ? Collections.emptyList() : Collections.unmodifiableCollection(byName.values());
    }

    public CropModifierStore copy() {
        CropModifierStore copy = new CropModifierStore();
        copy.nextOrder = this.nextOrder;
        for (Map.Entry<SlotKey, Map<String, CropModifierEntry>> slotEntry : entries.entrySet()) {
            copy.entries.put(slotEntry.getKey(), new LinkedHashMap<>(slotEntry.getValue()));
        }
        return copy;
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound root = new NBTTagCompound();
        root.setLong("nextOrder", nextOrder);
        NBTTagList list = new NBTTagList();
        for (Map.Entry<SlotKey, Map<String, CropModifierEntry>> slotEntry : entries.entrySet()) {
            SlotKey slot = slotEntry.getKey();
            for (CropModifierEntry entry : slotEntry.getValue().values()) {
                NBTTagCompound item = entry.writeToNBT();
                item.setString("target", slot.target.name());
                if (!slot.qualifier.isEmpty()) {
                    item.setString("qualifier", slot.qualifier);
                }
                list.appendTag(item);
            }
        }
        root.setTag("entries", list);
        return root;
    }

    public void readFromNBT(NBTTagCompound root) {
        entries.clear();
        nextOrder = 1L;
        if (root == null) return;
        long maxOrder = 0L;
        NBTTagList list = root.getTagList("entries", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound item = list.getCompoundTagAt(i);
            CropModifierEntry entry = CropModifierEntry.readFromNBT(item);
            if (entry == null || !item.hasKey("target")) continue;
            try {
                CropModifierTarget target = CropModifierTarget.valueOf(item.getString("target"));
                String qualifier = item.hasKey("qualifier") ? item.getString("qualifier") : SCALAR_QUALIFIER;
                SlotKey slot = new SlotKey(target, qualifier);
                entries.computeIfAbsent(slot, ignored -> new LinkedHashMap<>()).put(entry.getName(), entry);
                if (entry.getOrder() > maxOrder) {
                    maxOrder = entry.getOrder();
                }
            } catch (IllegalArgumentException ignored) {
                // Skip unknown target types from newer versions safely.
            }
        }
        nextOrder = Math.max(root.getLong("nextOrder"), maxOrder + 1L);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CropModifierStore)) return false;
        CropModifierStore that = (CropModifierStore) o;
        return entries.equals(that.entries);
    }

    @Override
    public int hashCode() {
        return entries.hashCode();
    }

    private static final class SlotKey {
        final CropModifierTarget target;
        final String qualifier;

        SlotKey(CropModifierTarget target, String qualifier) {
            this.target = target;
            this.qualifier = qualifier;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof SlotKey)) return false;
            SlotKey that = (SlotKey) o;
            return target == that.target && qualifier.equals(that.qualifier);
        }

        @Override
        public int hashCode() {
            return Objects.hash(target, qualifier);
        }
    }
}
