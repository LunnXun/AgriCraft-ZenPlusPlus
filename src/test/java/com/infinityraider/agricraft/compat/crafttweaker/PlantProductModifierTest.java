package com.infinityraider.agricraft.compat.crafttweaker;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.defaults.AgriDefaultConfig;
import com.agricraft.agricore.defaults.AgriDefaultConverter;
import com.agricraft.agricore.defaults.AgriDefaultLog;
import com.agricraft.agricore.defaults.AgriDefaultTranslator;
import com.agricraft.agricore.defaults.AgriDefaultValidator;
import com.agricraft.agricore.json.AgriLoader;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriProductList;
import com.agricraft.agricore.plant.AgriRequirement;
import com.agricraft.agricore.plant.AgriSoil;
import com.agricraft.agricore.plant.AgriStack;
import crafttweaker.api.item.IItemStack;
import crafttweaker.api.oredict.IOreDictEntry;
import crafttweaker.runtime.ScriptLoader;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.oredict.OreDictionary;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlantProductModifierTest {
    private PlantScriptRegistry registry;
    private ScriptLoader loader;

    @BeforeAll
    static void bootstrapMinecraft() {
        Bootstrap.register();
    }

    @BeforeEach
    void setUp() {
        resetCore();
        AgriCore.getSoils().addSoil(new AgriSoil("farmland_soil", "Farmland",
                Collections.singletonList(new AgriStack("minecraft:farmland"))));
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("product_modifier_test");
        loader.setMainName("product_modifier_test");
        registry.begin(loader, false);
    }

    @AfterEach
    void tearDown() {
        resetCore();
    }

    private static void resetCore() {
        AgriCore.init(new AgriDefaultLog(), new AgriDefaultTranslator(), new AgriDefaultValidator(),
                new AgriDefaultConverter(), new AgriDefaultConfig());
    }

    private PlantBuilder create(String id) {
        return new PlantBuilder(id, true, registry);
    }

    private PlantBuilder modify(String id) {
        return new PlantBuilder(id, false, registry);
    }

    private void apply() {
        registry.finish(loader, true);
        registry.apply(AgriCore.getPlants());
    }

    private AgriPlant seedPlant(String id, AgriProduct... products) {
        PlantData data = PlantData.defaults(id);
        data.requirement = new AgriRequirement(Collections.singletonList("farmland_soil"), Collections.emptyList(), 0, 16);
        data.products = new AgriProductList(new ArrayList<>(Arrays.asList(products)));
        AgriPlant plant = data.toPlant();
        AgriCore.getPlants().addPlant(plant);
        return plant;
    }

    @Test
    void plantProductFluentMethodsAreImmutableAndPreserveIds() {
        PlantProduct template = Plants.product(item(new ItemStack(Items.IRON_INGOT)), 1, 1, 0.25, true);
        PlantProduct primary = template.id("primary_iron").setChance(1.0).amount(2, 4).required(true);
        PlantProduct bonus = template.id("bonus_iron").setChance(0.0).required(false);

        create("example:ore_plant")
                .soil("farmland_soil")
                .product(primary)
                .product(bonus)
                .register();
        apply();

        AgriPlant plant = AgriCore.getPlants().getPlant("example:ore_plant");
        assertNotNull(plant);
        List<AgriProduct> products = plant.getProducts().getAll();
        assertEquals(2, products.size());

        assertEquals("primary_iron", products.get(0).getId());
        assertEquals(1.0, products.get(0).getChance());
        assertEquals(2, products.get(0).getMin());
        assertEquals(4, products.get(0).getMax());
        assertTrue(products.get(0).isRequired());

        assertEquals("bonus_iron", products.get(1).getId());
        assertEquals(0.0, products.get(1).getChance());
        assertEquals(1, products.get(1).getMin());
        assertEquals(1, products.get(1).getMax());
        assertFalse(products.get(1).isRequired());

        Random rand = new Random(12345L);
        for (int i = 0; i < 500; i++) {
            List<AgriProduct> rolled = plant.getProducts().getRandom(rand);
            assertEquals(1, rolled.size());
            assertEquals("primary_iron", rolled.get(0).getId());
        }
    }

    @Test
    void productAtAndProductByIdModifyEntriesAndSupportRenameInSameChain() {
        seedPlant("example:wheat",
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 3, 0.95, true),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 1, 1, 0.25, true));

        modify("example:wheat")
                .productAt(0).id("main").setChance(0.6).amount(2, 5).required(false).build()
                .productById("main").id("primary_wheat").setChance(0.75).build()
                .setProductChance(1, 0.0)
                .register();
        apply();

        AgriPlant plant = AgriCore.getPlants().getPlant("example:wheat");
        List<AgriProduct> products = plant.getProducts().getAll();
        assertEquals(2, products.size());
        assertEquals("primary_wheat", products.get(0).getId());
        assertEquals(0.75, products.get(0).getChance());
        assertEquals(2, products.get(0).getMin());
        assertEquals(5, products.get(0).getMax());
        assertFalse(products.get(0).isRequired());

        assertNull(products.get(1).getId());
        assertEquals(0.0, products.get(1).getChance());
    }

    @Test
    void variableStyleModifierWorksWithoutCallingBuildAndRejectsCallsAfterRegister() {
        seedPlant("example:variable_style",
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 2, 0.5, true));

        PlantBuilder builder = modify("example:variable_style");
        PlantProductModifier modifier = builder.productAt(0);
        modifier.id("main").setChance(0.85);
        builder.register();
        modifier.setChance(0.1);
        apply();

        AgriPlant plant = AgriCore.getPlants().getPlant("example:variable_style");
        assertEquals("main", plant.getProducts().getAll().get(0).getId());
        assertEquals(0.85, plant.getProducts().getAll().get(0).getChance());
    }

    @Test
    void modifyProductDistinguishesMetadataAndErrorsOnWildcardAmbiguity() {
        seedPlant("example:dyes",
                new AgriProduct(new AgriStack("minecraft:dye", 3, false, false, ""), 1, 2, 0.5, true),
                new AgriProduct(new AgriStack("minecraft:dye", 15, false, false, ""), 1, 2, 0.4, true));

        modify("example:dyes")
                .modifyProduct(item(new ItemStack(Items.DYE, 1, 3))).id("cocoa").setChance(0.8).build()
                .setProductChance(item(new ItemStack(Items.DYE, 1, 15)), 0.1)
                .register();
        apply();

        AgriPlant updated = AgriCore.getPlants().getPlant("example:dyes");
        assertEquals("cocoa", updated.getProducts().getAll().get(0).getId());
        assertEquals(0.8, updated.getProducts().getAll().get(0).getChance());
        assertEquals(0.1, updated.getProducts().getAll().get(1).getChance());

        // Now verify wildcard meta hitting both entries fails and preserves previous values
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("ambiguous_wildcard");
        registry.begin(loader, false);
        modify("example:dyes")
                .setProductChance(item(new ItemStack(Items.DYE, 1, OreDictionary.WILDCARD_VALUE)), 0.9)
                .register();
        apply();

        AgriPlant preserved = AgriCore.getPlants().getPlant("example:dyes");
        assertEquals(0.8, preserved.getProducts().getAll().get(0).getChance());
        assertEquals(0.1, preserved.getProducts().getAll().get(1).getChance());
    }

    @Test
    void modifyProductDistinguishesNbtRegardlessOfKeyOrderAndSupportsIgnoreTags() {
        seedPlant("example:nbt_products",
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, "{Quality:1,Tier:2}"), 1, 1, 0.5, true),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, "{Quality:2,Tier:2}"), 1, 1, 0.3, true),
                new AgriProduct(new AgriStack("oredict:ingotCopper", 0, true, true, ""), 1, 1, 0.2, true));

        ItemStack queryReordered = new ItemStack(Items.IRON_INGOT);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Tier", 2);
        tag.setInteger("Quality", 1);
        queryReordered.setTagCompound(tag);

        modify("example:nbt_products")
                .modifyProduct(item(queryReordered)).id("q1").setChance(0.9).build()
                .setProductChance(ore("ingotCopper"), 0.75)
                .register();
        apply();

        AgriPlant updated = AgriCore.getPlants().getPlant("example:nbt_products");
        assertEquals("q1", updated.getProducts().getAll().get(0).getId());
        assertEquals(0.9, updated.getProducts().getAll().get(0).getChance());
        assertEquals(0.3, updated.getProducts().getAll().get(1).getChance());
        assertEquals(0.75, updated.getProducts().getAll().get(2).getChance());

        // Untyped iron ingot (no NBT) must not match tagged products
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("untagged_miss");
        registry.begin(loader, false);
        modify("example:nbt_products")
                .setProductChance(item(new ItemStack(Items.IRON_INGOT)), 0.1)
                .register();
        apply();
        assertEquals(0.9, AgriCore.getPlants().getPlant("example:nbt_products").getProducts().getAll().get(0).getChance());

        // Ignoring Quality matches BOTH entries -> must error and preserve previous state
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("ignore_tags_ambiguous");
        registry.begin(loader, false);
        ItemStack tierOnly = new ItemStack(Items.IRON_INGOT);
        NBTTagCompound tierTag = new NBTTagCompound();
        tierTag.setInteger("Tier", 2);
        tierOnly.setTagCompound(tierTag);
        modify("example:nbt_products")
                .setProductChance(Plants.stack(item(tierOnly)).ignoreTags("Quality"), 0.1)
                .register();
        apply();
        assertEquals(0.9, AgriCore.getPlants().getPlant("example:nbt_products").getProducts().getAll().get(0).getChance());
        assertEquals(0.3, AgriCore.getPlants().getPlant("example:nbt_products").getProducts().getAll().get(1).getChance());
    }

    @Test
    void duplicateItemsRequireIndexOrIdAndAllowTargetedEditing() {
        seedPlant("example:dup_items",
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 1, 1, 0.5, true),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 2, 3, 0.25, true));

        modify("example:dup_items")
                .setProductChance(item(new ItemStack(Items.IRON_INGOT)), 0.9)
                .register();
        apply();
        assertEquals(0.5, AgriCore.getPlants().getPlant("example:dup_items").getProducts().getAll().get(0).getChance());
        assertEquals(0.25, AgriCore.getPlants().getPlant("example:dup_items").getProducts().getAll().get(1).getChance());

        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("index_disambiguate");
        registry.begin(loader, false);
        modify("example:dup_items")
                .productAt(1).id("extra_iron").setChance(0.8).build()
                .register();
        apply();
        List<AgriProduct> products = AgriCore.getPlants().getPlant("example:dup_items").getProducts().getAll();
        assertEquals(0.5, products.get(0).getChance());
        assertEquals("extra_iron", products.get(1).getId());
        assertEquals(0.8, products.get(1).getChance());
    }

    @Test
    void removeDeletesTargetAndRejectsCombiningWithEdits() {
        seedPlant("example:removable",
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 2, 0.9, true, "first"),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 1, 1, 0.3, true, "second"),
                new AgriProduct(new AgriStack("minecraft:gold_ingot", 0, false, false, ""), 1, 1, 0.1, true, "third"));

        // Invalid: mixing remove() with setChance()
        modify("example:removable").productAt(0).setChance(0.5).remove().build().register();
        modify("example:removable").productAt(0).remove().setChance(0.5).build().register();
        modify("example:removable").productAt(0).remove().remove().build().register();
        apply();
        assertEquals(3, AgriCore.getPlants().getPlant("example:removable").getProducts().getAll().size());

        // Valid removals by id and index
        registry = new PlantScriptRegistry();
        loader = new ScriptLoader("valid_remove");
        registry.begin(loader, false);
        modify("example:removable")
                .productById("second").remove().build()
                .productAt(1).setChance(0.4).build()
                .register();
        apply();

        List<AgriProduct> products = AgriCore.getPlants().getPlant("example:removable").getProducts().getAll();
        assertEquals(2, products.size());
        assertEquals("first", products.get(0).getId());
        assertEquals("third", products.get(1).getId());
        assertEquals(0.4, products.get(1).getChance());
    }

    @Test
    void invalidChancesAmountsIdsAndDuplicateIdsAreRejectedWithoutMutatingPlant() {
        seedPlant("example:guarded",
                new AgriProduct(new AgriStack("minecraft:wheat", 0, false, false, ""), 1, 3, 0.5, true, "main"),
                new AgriProduct(new AgriStack("minecraft:iron_ingot", 0, false, false, ""), 1, 1, 0.2, true));

        double[] badChances = {-0.01, 1.01, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (double bad : badChances) {
            modify("example:guarded").setProductChance(0, bad).register();
            modify("example:guarded").product(Plants.product(item(new ItemStack(Items.GOLD_INGOT)), 1, 1, 0.5, true).setChance(bad)).register();
        }
        modify("example:guarded").productAt(-1).setChance(0.8).build().register();
        modify("example:guarded").productAt(5).setChance(0.8).build().register();
        modify("example:guarded").productById("missing").setChance(0.8).build().register();
        modify("example:guarded").productAt(0).amount(0, 2).build().register();
        modify("example:guarded").productAt(0).amount(4, 2).build().register();
        modify("example:guarded").productAt(1).id("Bad ID").build().register();
        modify("example:guarded").productAt(1).id("").build().register();
        modify("example:guarded").productAt(1).id(null).build().register();
        modify("example:guarded").productAt(1).id("main").build().register();
        modify("example:guarded").product(Plants.product(item(new ItemStack(Items.GOLD_INGOT)), 1, 1, 0.5, true).id(null)).register();
        apply();

        AgriPlant plant = AgriCore.getPlants().getPlant("example:guarded");
        List<AgriProduct> products = plant.getProducts().getAll();
        assertEquals(2, products.size());
        assertEquals("main", products.get(0).getId());
        assertEquals(0.5, products.get(0).getChance());
        assertEquals(1, products.get(0).getMin());
        assertEquals(3, products.get(0).getMax());
        assertNull(products.get(1).getId());
        assertEquals(0.2, products.get(1).getChance());
    }

    @Test
    void gsonBackwardCompatibilityAndDuplicateIdValidationInProductList() {
        String legacyJson = "{\"min\":1,\"max\":3,\"chance\":0.95,\"required\":true,"
                + "\"item\":\"minecraft:wheat\",\"meta\":0,\"tags\":\"\",\"ignoreMeta\":false,\"ignoreTags\":[],\"useOreDict\":false}";
        AgriProduct legacy = AgriLoader.GSON.fromJson(legacyJson, AgriProduct.class);
        assertNull(legacy.getId());
        assertFalse(AgriLoader.GSON.toJson(legacy).contains("\"id\""));

        String namedJson = "{\"id\":\"bonus_iron\",\"min\":1,\"max\":1,\"chance\":0.25,\"required\":true,"
                + "\"item\":\"minecraft:iron_ingot\",\"meta\":0,\"tags\":\"\",\"ignoreMeta\":false,\"ignoreTags\":[],\"useOreDict\":false}";
        AgriProduct named = AgriLoader.GSON.fromJson(namedJson, AgriProduct.class);
        assertEquals("bonus_iron", named.getId());
        assertTrue(AgriLoader.GSON.toJson(named).contains("\"id\": \"bonus_iron\""));

        AgriProductList duplicateList = new AgriProductList(new ArrayList<>(Arrays.asList(
                named, named.withChance(0.5))));
        assertFalse(duplicateList.validate());
    }

    private static IItemStack item(ItemStack stack) {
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
