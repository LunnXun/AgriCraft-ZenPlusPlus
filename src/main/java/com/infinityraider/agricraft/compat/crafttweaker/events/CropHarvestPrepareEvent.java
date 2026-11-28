package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropModifiers;
import com.infinityraider.agricraft.farming.cropstate.CropHarvestSource;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.player.IPlayer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;
import stanhebben.zenscript.annotations.ZenSetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestPrepareEvent")
@ZenDoc("Event fired before a crop is harvested; can be canceled or customized.\nProperty 'source' values: HARVEST, AUTOMATED, BREAK, RAKE. Use 'modifiers' for temporary harvest modifiers.")
public final class CropHarvestPrepareEvent {
    private final CropContext crop;
    private final CropHarvestSource source;
    @Nullable
    private final EntityPlayer player;
    private final CropModifiers modifiers;
    private int resetStage;
    private final List<ItemStack> extraDrops;
    private boolean canceled;

    public CropHarvestPrepareEvent(CropContext crop, CropHarvestSource source, @Nullable EntityPlayer player,
                                   CropModifierStore tempModifiers, int resetStage,
                                   List<ItemStack> extraDrops, boolean canceled) {
        this.crop = crop;
        this.source = source;
        this.player = player;
        this.modifiers = new CropModifiers(tempModifiers, false, null);
        this.resetStage = resetStage;
        this.extraDrops = extraDrops;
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

    @ZenGetter("modifiers")
    public CropModifiers getModifiers() {
        return modifiers;
    }

    @ZenGetter("resetStage")
    public int getResetStage() {
        return resetStage;
    }

    @ZenSetter("resetStage")
    public void setResetStage(int stage) {
        if (stage < 0) {
            throw new IllegalArgumentException("Reset stage must be non-negative: " + stage);
        }
        this.resetStage = stage;
    }

    @ZenMethod
    @ZenDoc("Appends an extra non-empty item stack to the harvest drops.")
    public void addExtraDrop(IItemStack stack) {
        if (stack == null || !(stack.getInternal() instanceof ItemStack)) {
            throw new IllegalArgumentException("Extra drop must be a valid non-empty IItemStack");
        }
        ItemStack copy = ((ItemStack) stack.getInternal()).copy();
        if (copy.isEmpty()) {
            throw new IllegalArgumentException("Extra drop must not be empty");
        }
        extraDrops.add(copy);
    }

    @ZenGetter("extraDrops")
    public IItemStack[] getExtraDrops() {
        IItemStack[] view = new IItemStack[extraDrops.size()];
        for (int i = 0; i < extraDrops.size(); i++) {
            view[i] = CraftTweakerAdapters.toIItemStack(extraDrops.get(i));
        }
        return view;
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
    @ZenDoc("Cancels this harvest event.")
    public void cancel() {
        this.canceled = true;
    }

    public List<ItemStack> getExtraDropStacks() {
        List<ItemStack> copies = new ArrayList<>(extraDrops.size());
        for (ItemStack stack : extraDrops) {
            copies.add(stack.copy());
        }
        return copies;
    }
}
