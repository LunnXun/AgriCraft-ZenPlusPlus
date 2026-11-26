package com.infinityraider.agricraft.compat.crafttweaker;

import crafttweaker.api.data.DataBool;
import crafttweaker.api.data.DataByte;
import crafttweaker.api.data.DataByteArray;
import crafttweaker.api.data.DataDouble;
import crafttweaker.api.data.DataFloat;
import crafttweaker.api.data.DataInt;
import crafttweaker.api.data.DataIntArray;
import crafttweaker.api.data.DataList;
import crafttweaker.api.data.DataLong;
import crafttweaker.api.data.DataMap;
import crafttweaker.api.data.DataShort;
import crafttweaker.api.data.DataString;
import crafttweaker.api.data.IData;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.minecraft.CraftTweakerMC;
import crafttweaker.api.player.IPlayer;
import crafttweaker.api.world.IBlockPos;
import crafttweaker.api.world.IWorld;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagByteArray;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTTagShort;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

/**
 * Bridges Minecraft objects to CraftTweaker API wrappers. Uses {@link CraftTweakerMC} natively
 * in Forge runtime, and gracefully falls back to pure-MCP adapters under un-remapped unit tests.
 */
public final class CraftTweakerAdapters {
    private static volatile boolean useFallback = false;

    private CraftTweakerAdapters() {
    }

    @Nullable
    public static IWorld toIWorld(@Nullable World world) {
        if (world == null) return null;
        if (!useFallback) {
            try {
                return CraftTweakerMC.getIWorld(world);
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return (IWorld) Proxy.newProxyInstance(IWorld.class.getClassLoader(), new Class<?>[]{IWorld.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getInternal": return world;
                        case "isRemote": return world.isRemote;
                        case "isRaining": return world.isRaining();
                        case "isDayTime": return world.isDaytime();
                        case "getWorldTime": return world.getWorldTime();
                        case "getDimension": return world.provider == null ? 0 : world.provider.getDimension();
                        default: return defaultValue(method.getReturnType());
                    }
                });
    }

    @Nullable
    public static IBlockPos toIBlockPos(@Nullable BlockPos pos) {
        if (pos == null) return null;
        if (!useFallback) {
            try {
                return CraftTweakerMC.getIBlockPos(pos);
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return (IBlockPos) Proxy.newProxyInstance(IBlockPos.class.getClassLoader(), new Class<?>[]{IBlockPos.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getInternal": return pos;
                        case "getX": return pos.getX();
                        case "getY": return pos.getY();
                        case "getZ": return pos.getZ();
                        case "equals": return args != null && args.length == 1 && args[0] instanceof IBlockPos
                                && pos.equals(((IBlockPos) args[0]).getInternal());
                        case "hashCode": return pos.hashCode();
                        case "toString": return pos.toString();
                        default: return defaultValue(method.getReturnType());
                    }
                });
    }

    @Nullable
    public static IPlayer toIPlayer(@Nullable EntityPlayer player) {
        if (player == null) return null;
        if (!useFallback) {
            try {
                return CraftTweakerMC.getIPlayer(player);
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return (IPlayer) Proxy.newProxyInstance(IPlayer.class.getClassLoader(), new Class<?>[]{IPlayer.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getInternal": return player;
                        case "getName": return player.getName();
                        case "getUUID": return player.getUniqueID().toString();
                        case "isCreative": return player.isCreative();
                        case "getData": return toImmutableIData(player.getEntityData().copy());
                        default: return defaultValue(method.getReturnType());
                    }
                });
    }

    @Nullable
    public static IItemStack toIItemStack(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ItemStack copy = stack.copy();
        if (!useFallback) {
            try {
                return CraftTweakerMC.getIItemStack(copy);
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return fallbackItemStack(copy);
    }

    @Nullable
    public static IData toImmutableIData(@Nullable NBTBase nbt) {
        if (nbt == null) return null;
        if (!useFallback) {
            try {
                return CraftTweakerMC.getIData(nbt.copy());
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return nbtToData(nbt, true);
    }

    @Nullable
    public static NBTBase toNBT(@Nullable IData data) {
        if (data == null) return null;
        if (!useFallback) {
            try {
                return CraftTweakerMC.getNBT(data);
            } catch (LinkageError e) {
                useFallback = true;
            }
        }
        return dataToNbt(data);
    }

    private static IItemStack fallbackItemStack(ItemStack copy) {
        return (IItemStack) Proxy.newProxyInstance(IItemStack.class.getClassLoader(), new Class<?>[]{IItemStack.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getInternal": return copy;
                        case "getAmount": return copy.getCount();
                        case "getMetadata":
                        case "getDamage": return copy.getMetadata();
                        case "hasTag": return copy.hasTagCompound();
                        case "getTag": return copy.hasTagCompound() ? toImmutableIData(copy.getTagCompound()) : null;
                        case "isEmpty": return copy.isEmpty();
                        case "getName": return copy.getItem().getRegistryName() == null ? "" : copy.getItem().getRegistryName().toString();
                        case "matches":
                        case "matchesExact":
                            if (args != null && args.length == 1 && args[0] instanceof IItemStack
                                    && ((IItemStack) args[0]).getInternal() instanceof ItemStack) {
                                ItemStack other = (ItemStack) ((IItemStack) args[0]).getInternal();
                                return ItemStack.areItemsEqual(copy, other)
                                        && ItemStack.areItemStackTagsEqual(copy, other);
                            }
                            return false;
                        case "hasTransformers":
                        case "hasNewTransformers":
                            return false;
                        case "toString": return copy.toString();
                        default: return defaultValue(method.getReturnType());
                    }
                });
    }

    private static IData nbtToData(NBTBase nbt, boolean immutable) {
        if (nbt instanceof NBTTagCompound) {
            NBTTagCompound compound = (NBTTagCompound) nbt;
            Map<String, IData> map = new LinkedHashMap<>();
            for (String key : compound.getKeySet()) {
                map.put(key, nbtToData(compound.getTag(key), immutable));
            }
            return new DataMap(map, immutable);
        }
        if (nbt instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) nbt;
            List<IData> out = new ArrayList<>(list.tagCount());
            for (int i = 0; i < list.tagCount(); i++) {
                out.add(nbtToData(list.get(i), immutable));
            }
            return new DataList(out, immutable);
        }
        if (nbt instanceof NBTTagByte) return new DataByte(((NBTTagByte) nbt).getByte());
        if (nbt instanceof NBTTagShort) return new DataShort(((NBTTagShort) nbt).getShort());
        if (nbt instanceof NBTTagInt) return new DataInt(((NBTTagInt) nbt).getInt());
        if (nbt instanceof NBTTagLong) return new DataLong(((NBTTagLong) nbt).getLong());
        if (nbt instanceof NBTTagFloat) return new DataFloat(((NBTTagFloat) nbt).getFloat());
        if (nbt instanceof NBTTagDouble) return new DataDouble(((NBTTagDouble) nbt).getDouble());
        if (nbt instanceof NBTTagString) return new DataString(((NBTTagString) nbt).getString());
        if (nbt instanceof NBTTagByteArray) return new DataByteArray(((NBTTagByteArray) nbt).getByteArray(), immutable);
        if (nbt instanceof NBTTagIntArray) return new DataIntArray(((NBTTagIntArray) nbt).getIntArray(), immutable);
        return new DataString(nbt.toString());
    }

    private static NBTBase dataToNbt(IData data) {
        if (data instanceof DataBool) return new NBTTagByte((byte) (data.asBool() ? 1 : 0));
        if (data instanceof DataByte) return new NBTTagByte(data.asByte());
        if (data instanceof DataShort) return new NBTTagShort(data.asShort());
        if (data instanceof DataInt) return new NBTTagInt(data.asInt());
        if (data instanceof DataLong) return new NBTTagLong(data.asLong());
        if (data instanceof DataFloat) return new NBTTagFloat(data.asFloat());
        if (data instanceof DataDouble) return new NBTTagDouble(data.asDouble());
        if (data instanceof DataString) return new NBTTagString(data.asString());
        if (data instanceof DataByteArray) return new NBTTagByteArray(data.asByteArray());
        if (data instanceof DataIntArray) return new NBTTagIntArray(data.asIntArray());
        if (data instanceof DataList) {
            NBTTagList list = new NBTTagList();
            for (IData item : data.asList()) {
                NBTBase converted = dataToNbt(item);
                if (converted != null) list.appendTag(converted);
            }
            return list;
        }
        if (data instanceof DataMap) {
            NBTTagCompound compound = new NBTTagCompound();
            for (Map.Entry<String, IData> entry : data.asMap().entrySet()) {
                NBTBase converted = dataToNbt(entry.getValue());
                if (converted != null) compound.setTag(entry.getKey(), converted);
            }
            return compound;
        }
        return new NBTTagString(data.toString());
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == float.class) return 0.0F;
        if (type == double.class) return 0.0;
        if (List.class.isAssignableFrom(type)) return Collections.emptyList();
        return null;
    }
}
