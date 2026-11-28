package com.infinityraider.agricraft.compat.crafttweaker.crop;

import com.infinityraider.agricraft.compat.crafttweaker.CraftTweakerAdapters;
import crafttweaker.annotations.ZenDoc;
import crafttweaker.annotations.ZenRegister;
import crafttweaker.api.data.IData;
import crafttweaker.api.player.IPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.FakePlayer;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenGetter;

@ZenRegister
@ZenClass("mods.agricraft.crop.CropPlayerView")
@ZenDoc("Read-only view of a nearby player returned by CropContext.nearestPlayer(...) or nearbyPlayers(...).\nExposes player, name, uuid, distance, fake, nbt, and forgeData properties.")
public final class CropPlayerView {
    private final EntityPlayer player;
    private final double distance;

    public CropPlayerView(EntityPlayer player, double distance) {
        this.player = player;
        this.distance = distance;
    }

    @ZenGetter("player")
    public IPlayer getPlayer() {
        return CraftTweakerAdapters.toIPlayer(player);
    }

    @ZenGetter("name")
    public String getName() {
        return player.getName();
    }

    @ZenGetter("uuid")
    public String getUuid() {
        return player.getUniqueID().toString();
    }

    @ZenGetter("distance")
    public double getDistance() {
        return distance;
    }

    @ZenGetter("fake")
    public boolean isFake() {
        return player instanceof FakePlayer;
    }

    @ZenGetter("nbt")
    public IData getNbt() {
        NBTTagCompound snapshot = new NBTTagCompound();
        player.writeToNBT(snapshot);
        return CraftTweakerAdapters.toImmutableIData(snapshot);
    }

    @ZenGetter("forgeData")
    public IData getForgeData() {
        return CraftTweakerAdapters.toImmutableIData(player.getEntityData().copy());
    }
}
