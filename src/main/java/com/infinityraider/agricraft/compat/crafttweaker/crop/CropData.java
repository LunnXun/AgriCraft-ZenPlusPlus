package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.data.IData;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropData")
public final class CropData {
    private final NBTTagCompound tag;

    public CropData(NBTTagCompound tag) {
        this.tag = tag;
    }

    @ZenMethod
    public int getInt(String key, int defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getInteger(key) : defaultValue;
    }

    @ZenMethod
    public void setInt(String key, int value) {
        requireKey(key);
        tag.setInteger(key, value);
    }

    @ZenMethod
    public double getDouble(String key, double defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getDouble(key) : defaultValue;
    }

    @ZenMethod
    public void setDouble(String key, double value) {
        requireKey(key);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("CropData double value must be finite");
        }
        tag.setDouble(key, value);
    }

    @ZenMethod
    public boolean getBool(String key, boolean defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getBoolean(key) : defaultValue;
    }

    @ZenMethod
    public void setBool(String key, boolean value) {
        requireKey(key);
        tag.setBoolean(key, value);
    }

    @ZenMethod
    public String getString(String key, String defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getString(key) : defaultValue;
    }

    @ZenMethod
    public void setString(String key, String value) {
        requireKey(key);
        if (value == null) {
            throw new IllegalArgumentException("CropData string value must not be null");
        }
        tag.setString(key, value);
    }

    @ZenMethod
    public IData getData(String key) {
        requireKey(key);
        NBTBase entry = tag.getTag(key);
        return entry == null ? null : CraftTweakerAdapters.toImmutableIData(entry.copy());
    }

    @ZenMethod
    public void setData(String key, IData value) {
        requireKey(key);
        if (value == null) {
            throw new IllegalArgumentException("CropData value must not be null");
        }
        NBTBase converted = CraftTweakerAdapters.toNBT(value);
        if (converted == null) {
            throw new IllegalArgumentException("Unsupported IData value for key: " + key);
        }
        tag.setTag(key, converted);
    }

    @ZenMethod
    public IData asData() {
        return CraftTweakerAdapters.toImmutableIData(tag.copy());
    }

    @ZenMethod
    public boolean has(String key) {
        requireKey(key);
        return tag.hasKey(key);
    }

    @ZenMethod
    public boolean remove(String key) {
        requireKey(key);
        if (!tag.hasKey(key)) return false;
        tag.removeTag(key);
        return true;
    }

    @ZenMethod
    public void clear() {
        for (String key : new java.util.ArrayList<>(tag.getKeySet())) {
            tag.removeTag(key);
        }
    }

    @ZenGetter("empty")
    public boolean isEmpty() {
        return tag.isEmpty();
    }

    private static void requireKey(String key) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("CropData key must not be empty");
        }
    }
}
