package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropModifiers;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.cropstate.CropRemoveReason;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.data.IData;
import crafttweaker.api.player.IPlayer;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenRegister
@ZenClass("mods.agricraft.events.CropRemoveEvent")
@ZenDoc("Event fired when a plant is removed from crop sticks.\nProperty 'reason' values: BREAK, TROWEL, RAKE, SOIL_LOST, OVERTAKE, REPLACED.")
public final class CropRemoveEvent {
    private final CropContext crop;
    private final CropRemoveReason reason;
    @Nullable
    private final EntityPlayer player;
    private final CropModifiers modifiers;
    private final NBTTagCompound seedDropExtraNbt;

    public CropRemoveEvent(CropContext crop, CropRemoveReason reason, @Nullable EntityPlayer player,
                           CropModifierStore tempModifiers, NBTTagCompound seedDropExtraNbt) {
        this.crop = crop;
        this.reason = reason;
        this.player = player;
        this.modifiers = new CropModifiers(tempModifiers, false, null);
        this.seedDropExtraNbt = seedDropExtraNbt;
    }

    @ZenGetter("crop")
    public CropContext getCrop() {
        return crop;
    }

    @ZenGetter("reason")
    public String getReason() {
        return reason.name();
    }

    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("modifiers")
    public CropModifiers getModifiers() {
        return modifiers;
    }

    @ZenMethod
    @ZenDoc("Attaches a single NBT tag entry under key to the dropped seed item.")
    public void setSeedDropTag(String key, IData value) {
        if (key == null || key.trim().isEmpty()) {
            throw new IllegalArgumentException("Seed drop tag key must not be empty");
        }
        if (value == null) {
            throw new IllegalArgumentException("Seed drop tag value must not be null");
        }
        NBTBase converted = CraftTweakerAdapters.toNBT(value);
        if (converted == null) {
            throw new IllegalArgumentException("Unsupported IData value for seed drop tag: " + key);
        }
        seedDropExtraNbt.setTag(key, converted);
    }

    @ZenMethod
    @ZenDoc("Merges all entries from a map/compound IData into the dropped seed item's NBT.")
    public void setSeedDropData(IData data) {
        if (data == null) {
            throw new IllegalArgumentException("Seed drop data must not be null");
        }
        NBTBase converted = CraftTweakerAdapters.toNBT(data);
        if (!(converted instanceof NBTTagCompound)) {
            throw new IllegalArgumentException("Seed drop data must be a compound/map IData");
        }
        NBTTagCompound compound = (NBTTagCompound) converted;
        for (String key : compound.getKeySet()) {
            seedDropExtraNbt.setTag(key, compound.getTag(key).copy());
        }
    }

    public NBTTagCompound getSeedDropExtraNbt() {
        return seedDropExtraNbt;
    }
}
