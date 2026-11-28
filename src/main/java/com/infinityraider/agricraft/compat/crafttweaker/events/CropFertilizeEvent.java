package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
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
@ZenClass("mods.agricraft.events.CropFertilizeEvent")
@ZenDoc("Event fired before fertilizer is applied to a crop.\nAdjust 'allowed', 'consumeItem', 'skipDefaultGrowth', or 'canceled' to customize fertilization behavior.")
public final class CropFertilizeEvent {
    private final CropContext crop;
    @Nullable
    private final EntityPlayer player;
    @Nullable
    private final ItemStack fertilizerItem;
    @Nullable
    private final String fertilizerId;
    private final boolean canTriggerMutation;
    private boolean allowed;
    private boolean consumeItem;
    private boolean skipDefaultGrowth;
    private boolean canceled;

    public CropFertilizeEvent(CropContext crop, @Nullable EntityPlayer player,
                              @Nullable ItemStack fertilizerItem, @Nullable String fertilizerId,
                              boolean canTriggerMutation, boolean allowed, boolean consumeItem,
                              boolean skipDefaultGrowth, boolean canceled) {
        this.crop = crop;
        this.player = player;
        this.fertilizerItem = fertilizerItem == null || fertilizerItem.isEmpty() ? null : fertilizerItem.copy();
        this.fertilizerId = fertilizerId;
        this.canTriggerMutation = canTriggerMutation;
        this.allowed = allowed;
        this.consumeItem = consumeItem;
        this.skipDefaultGrowth = skipDefaultGrowth;
        this.canceled = canceled;
    }

    @ZenGetter("crop")
    public CropContext getCrop() {
        return crop;
    }

    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("fertilizerItem")
    public IItemStack getFertilizerItem() {
        return CraftTweakerAdapters.toIItemStack(fertilizerItem);
    }

    @ZenGetter("fertilizerId")
    public String getFertilizerId() {
        return fertilizerId;
    }

    @ZenGetter("canTriggerMutation")
    public boolean canTriggerMutation() {
        return canTriggerMutation;
    }

    @ZenGetter("allowed")
    public boolean isAllowed() {
        return allowed;
    }

    @ZenSetter("allowed")
    public void setAllowed(boolean value) {
        this.allowed = value;
    }

    @ZenGetter("consumeItem")
    public boolean isConsumeItem() {
        return consumeItem;
    }

    @ZenSetter("consumeItem")
    public void setConsumeItem(boolean value) {
        this.consumeItem = value;
    }

    @ZenGetter("skipDefaultGrowth")
    public boolean isSkipDefaultGrowth() {
        return skipDefaultGrowth;
    }

    @ZenSetter("skipDefaultGrowth")
    public void setSkipDefaultGrowth(boolean value) {
        this.skipDefaultGrowth = value;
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
    @ZenDoc("Cancels this fertilization event.")
    public void cancel() {
        this.canceled = true;
    }
}
