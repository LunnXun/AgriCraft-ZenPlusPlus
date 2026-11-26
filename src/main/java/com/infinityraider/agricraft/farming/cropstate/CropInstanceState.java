package com.infinityraider.agricraft.farming.cropstate;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;

/**
 * Per-crop runtime state separating full disk persistence from lean client sync data.
 */
public final class CropInstanceState {
    public static final String NBT_CUSTOM_DATA = "agri_zen_data";
    public static final String NBT_MODIFIERS = "agri_zen_modifiers";
    public static final String NBT_TOOLTIPS = "agri_zen_tooltips";
    public static final String NBT_TROWEL_STATE = "agri_zen_trowel_state";

    private NBTTagCompound customData = new NBTTagCompound();
    private CropModifierStore modifiers = new CropModifierStore();
    private LinkedHashMap<String, String> tooltips = new LinkedHashMap<>();

    public NBTTagCompound getCustomData() {
        return customData;
    }

    public CropModifierStore getModifiers() {
        return modifiers;
    }

    public Map<String, String> getTooltips() {
        return tooltips;
    }

    public Map<String, String> getTooltipsView() {
        return Collections.unmodifiableMap(tooltips);
    }

    public void setTooltip(String key, String text) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("Tooltip key must not be empty");
        }
        if (text == null) {
            throw new IllegalArgumentException("Tooltip text must not be null");
        }
        tooltips.put(key.trim(), text);
    }

    public boolean removeTooltip(String key) {
        if (key == null) return false;
        return tooltips.remove(key.trim()) != null;
    }

    public void clearTooltips() {
        tooltips.clear();
    }

    public void clear() {
        customData = new NBTTagCompound();
        modifiers.clear();
        tooltips.clear();
    }

    public boolean isEmpty() {
        return customData.isEmpty() && modifiers.isEmpty() && tooltips.isEmpty();
    }

    public boolean hasVisualState() {
        return !tooltips.isEmpty();
    }

    public CropInstanceState copy() {
        CropInstanceState copy = new CropInstanceState();
        copy.customData = this.customData.copy();
        copy.modifiers = this.modifiers.copy();
        copy.tooltips = new LinkedHashMap<>(this.tooltips);
        return copy;
    }

    public void copyFrom(CropInstanceState other) {
        if (other == null) {
            clear();
            return;
        }
        this.customData = other.customData.copy();
        this.modifiers = other.modifiers.copy();
        this.tooltips = new LinkedHashMap<>(other.tooltips);
    }

    public void writeFullNBT(NBTTagCompound tag) {
        if (!customData.isEmpty()) {
            tag.setTag(NBT_CUSTOM_DATA, customData.copy());
        }
        if (!modifiers.isEmpty()) {
            tag.setTag(NBT_MODIFIERS, modifiers.writeToNBT());
        }
        writeSyncNBT(tag);
    }

    public void readFullNBT(NBTTagCompound tag) {
        clear();
        if (tag == null) return;
        if (tag.hasKey(NBT_CUSTOM_DATA, Constants.NBT.TAG_COMPOUND)) {
            customData = tag.getCompoundTag(NBT_CUSTOM_DATA).copy();
        }
        if (tag.hasKey(NBT_MODIFIERS, Constants.NBT.TAG_COMPOUND)) {
            modifiers.readFromNBT(tag.getCompoundTag(NBT_MODIFIERS));
        }
        readSyncNBT(tag);
    }

    public void writeSyncNBT(NBTTagCompound tag) {
        if (tooltips.isEmpty()) return;
        NBTTagList list = new NBTTagList();
        for (Map.Entry<String, String> entry : tooltips.entrySet()) {
            NBTTagCompound item = new NBTTagCompound();
            item.setString("k", entry.getKey());
            item.setString("v", entry.getValue());
            list.appendTag(item);
        }
        tag.setTag(NBT_TOOLTIPS, list);
    }

    public void readSyncNBT(NBTTagCompound tag) {
        tooltips.clear();
        if (tag == null || !tag.hasKey(NBT_TOOLTIPS, Constants.NBT.TAG_LIST)) return;
        NBTTagList list = tag.getTagList(NBT_TOOLTIPS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound item = list.getCompoundTagAt(i);
            String key = item.getString("k");
            if (!key.isEmpty()) {
                tooltips.put(key, item.getString("v"));
            }
        }
    }

    public boolean visualEquals(CropInstanceState other) {
        if (other == null) {
            return tooltips.isEmpty();
        }
        return this.tooltips.equals(other.tooltips);
    }

    public boolean dataEquals(CropInstanceState other) {
        if (other == null) {
            return isEmpty();
        }
        return this.customData.equals(other.customData)
                && this.modifiers.equals(other.modifiers)
                && this.tooltips.equals(other.tooltips);
    }
}
