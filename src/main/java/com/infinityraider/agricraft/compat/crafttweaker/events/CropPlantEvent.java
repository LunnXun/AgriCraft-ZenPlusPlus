package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.farming.cropstate.CropPlantSource;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.player.IPlayer;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;
import stanhebben.zenscript.annotations.ZenSetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropPlantEvent")
@ZenDoc("Event fired before a seed is planted on crop sticks; can be canceled.\nProperty 'source' values: PLAYER, AUTOMATED, SPREAD, MUTATION, SPAWN, TROWEL.")
public final class CropPlantEvent {
    private final CropContext crop;
    private final CropPlantSource source;
    @Nullable
    private final EntityPlayer player;
    @Nullable
    private final ItemStack seedItem;
    private boolean canceled;

    public CropPlantEvent(CropContext crop, CropPlantSource source, @Nullable EntityPlayer player,
                          @Nullable ItemStack seedItem, boolean canceled) {
        this.crop = crop;
        this.source = source;
        this.player = player;
        this.seedItem = seedItem == null || seedItem.isEmpty() ? null : seedItem.copy();
        this.canceled = canceled;
    }

    @ZenGetter("crop")
    public CropContext getCrop() {
        return crop;
    }

    @ZenGetter("source")
    public String getSource() {
        return source.name();
    }

    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("seedItem")
    public IItemStack getSeedItem() {
        return CraftTweakerAdapters.toIItemStack(seedItem);
    }

    @ZenGetter("canceled")
    public boolean isCanceled() {
        return canceled;
    }

    @ZenSetter("canceled")
    public void setCanceled(boolean value) {
        this.canceled = value;
    }

    @ZenMethod
    @ZenDoc("Cancels this planting event.")
    public void cancel() {
        this.canceled = true;
    }
}
