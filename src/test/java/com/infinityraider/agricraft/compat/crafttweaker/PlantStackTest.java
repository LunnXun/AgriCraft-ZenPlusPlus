package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.api.item.IIngredient;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import java.util.Collections;
import java.util.List;
import java.lang.reflect.Proxy;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlantStackTest {

    @Test
    void arbitraryIngredientsAreRejectedInsteadOfReducingThemToTheirItems() {
        IIngredient ingredient = (IIngredient) Proxy.newProxyInstance(IIngredient.class.getClassLoader(),
                new Class<?>[]{IIngredient.class}, (proxy, method, args) -> {
                    if (method.getReturnType() == boolean.class) return false;
                    throw new AssertionError("Unexpected ingredient evaluation: " + method.getName());
                });
        assertThrows(IllegalArgumentException.class, () -> new PlantStack(ingredient).resolve());
    }

    @Test
    void itemTransformersAreRejected() {
        for (String transformer : new String[]{"hasTransformers", "hasNewTransformers"}) {
            IItemStack ingredient = (IItemStack) Proxy.newProxyInstance(IItemStack.class.getClassLoader(),
                    new Class<?>[]{IItemStack.class}, (proxy, method, args) -> {
                        if (method.getReturnType() == boolean.class) return method.getName().equals(transformer);
                        throw new AssertionError("Unexpected item evaluation: " + method.getName());
                    });
            assertThrows(IllegalArgumentException.class, () -> new PlantStack(ingredient).resolve());
        }
    }

    @Test
    void itemStacksRetainRegistryIdMetadataAndNbt() {
        Bootstrap.register();
        ItemStack nativeStack = new ItemStack(Items.IRON_INGOT, 1, 7);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("quality", 4);
        nativeStack.setTagCompound(tag);

        AgriStack result = new PlantStack(itemStack(nativeStack)).ignoreMeta(false)
                .ignoreTags("quality").resolve();

        assertEquals("minecraft:iron_ingot", result.getItem());
        assertEquals(7, result.getMeta());
        assertFalse(result.isIgnoreMeta());
        assertEquals(tag.toString(), result.getTags());
        assertEquals(Collections.singletonList("quality"), result.getIgnoreTags());
    }

    @Test
    void oreEntriesKeepTheExactOreNameInsteadOfOnlyTheirRepresentativeItem() {
        Bootstrap.register();
        AgriStack result = new PlantStack(ore("containIron")).resolve();

        assertEquals("oredict:containIron", result.getItem());
        assertTrue(result.isIgnoreMeta());
        assertTrue(result.isUseOreDict());
    }

    private static IItemStack itemStack(ItemStack stack) {
        return (IItemStack) Proxy.newProxyInstance(IItemStack.class.getClassLoader(),
                new Class<?>[]{IItemStack.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getInternal")) return stack;
                    if (method.getName().equals("hasTransformers") || method.getName().equals("hasNewTransformers")) return false;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    if (List.class.isAssignableFrom(method.getReturnType())) return Collections.emptyList();
                    return null;
                });
    }

    private static IOreDictEntry ore(String name) {
        return (IOreDictEntry) Proxy.newProxyInstance(IOreDictEntry.class.getClassLoader(),
                new Class<?>[]{IOreDictEntry.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getName")) return name;
                    if (method.getName().equals("hasTransformers") || method.getName().equals("hasNewTransformers")) return false;
                    if (method.getReturnType() == boolean.class) return false;
                    if (method.getReturnType() == int.class) return 0;
                    if (List.class.isAssignableFrom(method.getReturnType())) return Collections.emptyList();
                    return null;
                });
    }
}
