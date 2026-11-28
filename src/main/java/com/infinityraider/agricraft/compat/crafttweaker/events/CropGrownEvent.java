package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.farming.cropstate.CropGrowthSource;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.player.IPlayer;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropGrownEvent")
@ZenDoc("Event fired after a crop advances in growth stage.\nProperty 'source' values: NATURAL, FERTILIZER.")
public final class CropGrownEvent {
    private final CropContext crop;
    private final CropGrowthSource source;
    @Nullable
    private final EntityPlayer player;
    private final int fromStage;
    private final int toStage;
    private final boolean becameMature;

    public CropGrownEvent(CropContext crop, CropGrowthSource source, @Nullable EntityPlayer player,
                          int fromStage, int toStage, boolean becameMature) {
        this.crop = crop;
        this.source = source;
        this.player = player;
        this.fromStage = fromStage;
        this.toStage = toStage;
        this.becameMature = becameMature;
    }

    @ZenGetter("crop")
    public CropContext getCrop() {
        return crop;
    }

    @ZenGetter("source")
    public String getSource() {
        return source.name();
    }

    @Nullable
    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("fromStage")
    public int getFromStage() {
        return fromStage;
    }

    @ZenGetter("toStage")
    public int getToStage() {
        return toStage;
    }

    @ZenGetter("delta")
    public int getDelta() {
        return toStage - fromStage;
    }

    @ZenGetter("becameMature")
    public boolean isBecameMature() {
        return becameMature;
    }
}
