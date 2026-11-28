package com.infinityraider.agricraft.compat.crafttweaker.events;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import com.infinityraider.agricraft.compat.crafttweaker.crop.CropContext;
import com.infinityraider.agricraft.farming.cropstate.CropHarvestSource;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.player.IPlayer;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;

@ZenRegister
@ZenClass("mods.agricraft.events.CropHarvestedEvent")
@ZenDoc("Event fired after a crop has been harvested.\nProperty 'source' values: HARVEST, AUTOMATED, BREAK, RAKE.")
public final class CropHarvestedEvent {
    private final CropContext crop;
    private final CropHarvestSource source;
    @Nullable
    private final EntityPlayer player;
    private final List<ItemStack> drops;
    private final int resetStage;

    public CropHarvestedEvent(CropContext crop, CropHarvestSource source, @Nullable EntityPlayer player,
                              List<ItemStack> drops, int resetStage) {
        this.crop = crop;
        this.source = source;
        this.player = player;
        this.drops = drops;
        this.resetStage = resetStage;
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

    @ZenGetter("drops")
    public IItemStack[] getDrops() {
        IItemStack[] view = new IItemStack[drops.size()];
        for (int i = 0; i < drops.size(); i++) {
            view[i] = CraftTweakerAdapters.toIItemStack(drops.get(i));
        }
        return view;
    }

    @ZenGetter("resetStage")
    public int getResetStage() {
        return resetStage;
    }
}
