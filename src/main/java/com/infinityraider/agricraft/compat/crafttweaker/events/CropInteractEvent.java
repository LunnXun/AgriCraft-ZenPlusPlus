package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.player.IPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;
import stanhebben.zenscript.annotations.ZenSetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropInteractEvent")
public final class CropInteractEvent {
    private final CropContext crop;
    private final EntityPlayer player;
    private final EnumHand hand;
    private final ItemStack heldItem;
    private boolean canceled;
    private int consumeCount;
    private boolean consumeIgnoreCreative;

    public CropInteractEvent(CropContext crop, EntityPlayer player, EnumHand hand, ItemStack heldItem,
                             boolean canceled, int consumeCount, boolean consumeIgnoreCreative) {
        this.crop = crop;
        this.player = player;
        this.hand = hand;
        this.heldItem = heldItem == null || heldItem.isEmpty() ? ItemStack.EMPTY : heldItem.copy();
        this.canceled = canceled;
        this.consumeCount = consumeCount;
        this.consumeIgnoreCreative = consumeIgnoreCreative;
    }

    @ZenGetter("crop")
    public CropContext getCrop() {
        return crop;
    }

    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("hand")
    public String getHand() {
        return hand.name();
    }

    @ZenGetter("heldItem")
    public IItemStack getHeldItem() {
        return CraftTweakerAdapters.toIItemStack(heldItem);
    }

    @ZenMethod
    public void consumeHeldItem(int count) {
        consumeHeldItem(count, false);
    }

    @ZenMethod
    public void consumeHeldItem(int count, boolean ignoreCreative) {
        if (count < 0) {
            throw new IllegalArgumentException("Consume count must be non-negative: " + count);
        }
        this.consumeCount += count;
        if (ignoreCreative) {
            this.consumeIgnoreCreative = true;
        }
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
    public void cancel() {
        this.canceled = true;
    }

    public int getConsumeCount() {
        return consumeCount;
    }

    public boolean isConsumeIgnoreCreative() {
        return consumeIgnoreCreative;
    }
}
