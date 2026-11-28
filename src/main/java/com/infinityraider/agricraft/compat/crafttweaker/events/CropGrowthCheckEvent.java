package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropModifiers;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.player.IPlayer;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;
import stanhebben.zenscript.annotations.ZenMethod;
import stanhebben.zenscript.annotations.ZenSetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropGrowthCheckEvent")
@ZenDoc("Event fired before a crop attempts to grow; can be canceled or adjusted.\nProperty 'source' values: NATURAL, FERTILIZER. Use 'modifiers' for temporary single-tick modifiers.")
public final class CropGrowthCheckEvent {
    private final CropContext crop;
    private final CropGrowthSource source;
    @Nullable
    private final EntityPlayer player;
    private final boolean baseFertile;
    private boolean fertile;
    private int growthStep;
    private final CropModifiers modifiers;
    private boolean canceled;

    public CropGrowthCheckEvent(CropContext crop, CropGrowthSource source, @Nullable EntityPlayer player,
                                boolean baseFertile, boolean fertile, int growthStep,
                                CropModifierStore tempModifiers, boolean canceled) {
        this.crop = crop;
        this.source = source;
        this.player = player;
        this.baseFertile = baseFertile;
        this.fertile = fertile;
        this.growthStep = growthStep;
        this.modifiers = new CropModifiers(tempModifiers, false, null);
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

    @ZenGetter("baseFertile")
    public boolean isBaseFertile() {
        return baseFertile;
    }

    @ZenGetter("fertile")
    public boolean isFertile() {
        return fertile;
    }

    @ZenSetter("fertile")
    public void setFertile(boolean value) {
        this.fertile = value;
    }

    @ZenGetter("growthStep")
    public int getGrowthStep() {
        return growthStep;
    }

    @ZenSetter("growthStep")
    public void setGrowthStep(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("Growth step must be non-negative: " + value);
        }
        this.growthStep = value;
    }

    @ZenGetter("modifiers")
    public CropModifiers getModifiers() {
        return modifiers;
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
    @ZenDoc("Cancels this growth attempt.")
    public void cancel() {
        this.canceled = true;
    }
}
