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
    public static final String NBT_STAGE = "agri_zen_stage";
    public static final String NBT_TROWEL_STATE = "agri_zen_trowel_state";

    private NBTTagCompound customData = new NBTTagCompound();
    private CropModifierStore modifiers = new CropModifierStore();
    private LinkedHashMap<String, String> tooltips = new LinkedHashMap<>();
    private double canonicalStep;
    private int effectiveStages;
    private boolean matureLocked;
    private int renderStageOverride = -1;

    public double getCanonicalStep() {
        return canonicalStep;
    }

    public int getEffectiveStages() {
        return effectiveStages;
    }

    public void setEffectiveStages(int stages) {
        this.effectiveStages = stages <= 0 ? 0 : Math.min(stages, CropStageMath.MAX_STAGES);
    }

    public boolean isMatureLocked() {
        return matureLocked;
    }

    public int getRenderStageOverride() {
        return renderStageOverride;
    }

    public void setRenderStageOverride(int frame) {
        this.renderStageOverride = Math.max(-1, frame);
    }

    public void clearRenderStageOverride() {
        this.renderStageOverride = -1;
    }

    public void applyStage(CropStageMath.StageSnapshot stage, int baseStages, int effectiveStages) {
        this.canonicalStep = stage.getCanonicalStep();
        this.matureLocked = stage.isMatureLocked();
        setEffectiveStages(effectiveStages != baseStages || matureLocked ? effectiveStages : 0);
    }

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
        canonicalStep = 0.0;
        effectiveStages = 0;
        matureLocked = false;
        renderStageOverride = -1;
    }

    public boolean isEmpty() {
        return customData.isEmpty() && modifiers.isEmpty() && canonicalStep <= 0.0 && !hasVisualState();
    }

    public boolean hasVisualState() {
        return !tooltips.isEmpty() || effectiveStages > 0 || matureLocked || renderStageOverride >= 0;
    }

    public CropInstanceState copy() {
        CropInstanceState copy = new CropInstanceState();
        copy.copyFrom(this);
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
        this.canonicalStep = other.canonicalStep;
        this.effectiveStages = other.effectiveStages;
        this.matureLocked = other.matureLocked;
        this.renderStageOverride = other.renderStageOverride;
    }

    public void writeFullNBT(NBTTagCompound tag) {
        if (!customData.isEmpty()) {
            tag.setTag(NBT_CUSTOM_DATA, customData.copy());
        }
        if (!modifiers.isEmpty()) {
            tag.setTag(NBT_MODIFIERS, modifiers.writeToNBT());
        }
        writeTooltips(tag);
        writeStageNBT(tag, true);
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
        double step = tag.getCompoundTag(NBT_STAGE).getDouble("c");
        canonicalStep = Double.isFinite(step) && step > 0.0 ? step : 0.0;
    }

    public void writeSyncNBT(NBTTagCompound tag) {
        writeTooltips(tag);
        writeStageNBT(tag, false);
    }

    private void writeStageNBT(NBTTagCompound tag, boolean full) {
        if ((!full || canonicalStep <= 0.0) && effectiveStages <= 0 && !matureLocked && renderStageOverride < 0) {
            return;
        }
        NBTTagCompound stage = new NBTTagCompound();
        if (full && canonicalStep > 0.0) stage.setDouble("c", canonicalStep);
        if (effectiveStages > 0) stage.setInteger("e", effectiveStages);
        if (matureLocked) stage.setBoolean("m", true);
        if (renderStageOverride >= 0) stage.setInteger("r", renderStageOverride);
        tag.setTag(NBT_STAGE, stage);
    }

    private void writeTooltips(NBTTagCompound tag) {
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
        NBTTagCompound stage = tag == null ? new NBTTagCompound() : tag.getCompoundTag(NBT_STAGE);
        setEffectiveStages(stage.getInteger("e"));
        matureLocked = stage.getBoolean("m");
        renderStageOverride = stage.hasKey("r", Constants.NBT.TAG_ANY_NUMERIC) ? Math.max(-1, stage.getInteger("r")) : -1;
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
            return !hasVisualState();
        }
        return this.tooltips.equals(other.tooltips)
                && this.effectiveStages == other.effectiveStages
                && this.matureLocked == other.matureLocked
                && this.renderStageOverride == other.renderStageOverride;
    }

    public boolean dataEquals(CropInstanceState other) {
        if (other == null) {
            return isEmpty();
        }
        return this.customData.equals(other.customData)
                && this.modifiers.equals(other.modifiers)
                && Double.compare(this.canonicalStep, other.canonicalStep) == 0
                && visualEquals(other);
    }
}
