package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.data.IData;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropData")
@ZenDoc("Persistent per-crop key-value NBT storage accessed via event.crop.data. Keys must be non-empty.")
public final class CropData {
    private final NBTTagCompound tag;

    public CropData(NBTTagCompound tag) {
        this.tag = tag;
    }

    @ZenMethod
    @ZenDoc("Gets the integer stored under key, or defaultValue if absent.")
    public int getInt(String key, int defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getInteger(key) : defaultValue;
    }

    @ZenMethod
    @ZenDoc("Stores an integer value under key.")
    public void setInt(String key, int value) {
        requireKey(key);
        tag.setInteger(key, value);
    }

    @ZenMethod
    @ZenDoc("Gets the double stored under key, or defaultValue if absent.")
    public double getDouble(String key, double defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getDouble(key) : defaultValue;
    }

    @ZenMethod
    @ZenDoc("Stores a finite double value under key.")
    public void setDouble(String key, double value) {
        requireKey(key);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("CropData double value must be finite");
        }
        tag.setDouble(key, value);
    }

    @ZenMethod
    @ZenDoc("Gets the boolean stored under key, or defaultValue if absent.")
    public boolean getBool(String key, boolean defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getBoolean(key) : defaultValue;
    }

    @ZenMethod
    @ZenDoc("Stores a boolean value under key.")
    public void setBool(String key, boolean value) {
        requireKey(key);
        tag.setBoolean(key, value);
    }

    @ZenMethod
    @ZenDoc("Gets the string stored under key, or defaultValue if absent.")
    public String getString(String key, String defaultValue) {
        requireKey(key);
        return tag.hasKey(key) ? tag.getString(key) : defaultValue;
    }

    @ZenMethod
    @ZenDoc("Stores a non-null string value under key.")
    public void setString(String key, String value) {
        requireKey(key);
        if (value == null) {
            throw new IllegalArgumentException("CropData string value must not be null");
        }
        tag.setString(key, value);
    }

    @ZenMethod
    @ZenDoc("Returns an immutable IData copy of the NBT entry stored under key, or null if absent.")
    public IData getData(String key) {
        requireKey(key);
        NBTBase entry = tag.getTag(key);
        return entry == null ? null : CraftTweakerAdapters.toImmutableIData(entry.copy());
    }

    @ZenMethod
    @ZenDoc("Stores a non-null CraftTweaker IData value under key.")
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
    @ZenDoc("Returns an immutable IData snapshot of all custom data stored on this crop.")
    public IData asData() {
        return CraftTweakerAdapters.toImmutableIData(tag.copy());
    }

    @ZenMethod
    @ZenDoc("Returns true if an entry exists for key.")
    public boolean has(String key) {
        requireKey(key);
        return tag.hasKey(key);
    }

    @ZenMethod
    @ZenDoc("Removes the entry for key and returns true if it existed.")
    public boolean remove(String key) {
        requireKey(key);
        if (!tag.hasKey(key)) return false;
        tag.removeTag(key);
        return true;
    }

    @ZenMethod
    @ZenDoc("Removes all custom data entries on this crop.")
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
