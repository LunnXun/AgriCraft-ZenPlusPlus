package com.infinityraider.agricraft.api.v1.util;

import com.infinityraider.agricraft.core.ModConverter;
import java.util.Collections;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FuzzyStackOreDictTest {

    @Test
    void convertedOreOnlyMatchesTheRequestedNameDespiteAnotherSharedOre() {
        Bootstrap.register();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        OreDictionary.registerOre("agricraftZenExactIron", iron);
        OreDictionary.registerOre("agricraftZenSharedMetal", iron);
        OreDictionary.registerOre("agricraftZenSharedMetal", gold);

        FuzzyStack condition = new ModConverter().toStack(FuzzyStack.class,
                "oredict:agricraftZenExactIron", 0, 1, "", true, true, Collections.emptyList()).get();

        assertTrue(condition.equals(iron));
        assertFalse(condition.equals(gold));
        assertFalse(new FuzzyStack(gold).equals(condition));
    }

    @Test
    void namedOreEntriesDoNotMatchThroughAnotherSharedOreName() {
        Bootstrap.register();
        ItemStack stack = new ItemStack(Items.IRON_INGOT);
        OreDictionary.registerOre("agricraftZenTestIron", stack);
        OreDictionary.registerOre("agricraftZenTestShared", stack);

        FuzzyStack iron = new FuzzyStack(stack, true, true, Collections.emptyList(), "agricraftZenTestIron");
        FuzzyStack shared = new FuzzyStack(stack, true, true, Collections.emptyList(), "agricraftZenTestShared");
        FuzzyStack plain = new FuzzyStack(stack, true, true);

        assertFalse(iron.equals(shared));
        assertTrue(iron.equals(plain));
    }
}
