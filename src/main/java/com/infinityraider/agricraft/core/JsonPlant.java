/*
 * Vanilla Crop Class.
 */
package com.infinityraider.agricraft.core;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.plant.AgriPlant;
import com.agricraft.agricore.plant.AgriProduct;
import com.agricraft.agricore.plant.AgriTexture;
import com.infinityraider.agricraft.api.v1.crop.IAgriCrop;
import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.api.v1.render.RenderMethod;
import com.infinityraider.agricraft.api.v1.requirement.BlockCondition;
import com.infinityraider.agricraft.api.v1.requirement.IGrowthReqBuilder;
import com.infinityraider.agricraft.api.v1.requirement.IGrowthRequirement;
import com.infinityraider.agricraft.api.v1.stat.IAgriStat;
import com.infinityraider.agricraft.api.v1.util.BlockRange;
import com.infinityraider.agricraft.api.v1.util.FuzzyStack;
import com.infinityraider.agricraft.farming.PlantStats;
import com.infinityraider.agricraft.farming.cropstate.CropModifierPipeline;
import com.infinityraider.agricraft.farming.cropstate.CropModifierStore;
import com.infinityraider.agricraft.farming.growthrequirement.GrowthReqBuilder;
import com.infinityraider.agricraft.init.AgriItems;
import com.infinityraider.agricraft.reference.AgriNBT;
import com.infinityraider.agricraft.reference.AgriProperties;
import com.infinityraider.agricraft.reference.Constants;
import com.infinityraider.agricraft.renderers.PlantRenderer;
import com.infinityraider.infinitylib.render.tessellation.ITessellator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;

import infinityraider.infinitylib.Tags;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class JsonPlant implements IAgriPlant {

    private final AgriPlant plant;

    private final List<FuzzyStack> seedItems;
    private final IGrowthRequirement growthRequirement;

    public JsonPlant(AgriPlant plant) {
        this.plant = Objects.requireNonNull(plant, "A JSONPlant may not consist of a null AgriPlant! Why would you even try that!?");
        this.seedItems = initSeedItemsListJSON(plant);
        this.growthRequirement = initGrowthRequirementJSON(plant);
    }

    @Override
    public boolean isWeed() {
        return this.plant.isWeedable();
    }

    @Override
    public boolean isAggressive() {
        return this.plant.isAgressive();
    }

    @Override
    public boolean isFertilizable() {
        return this.plant.canBonemeal();
    }

    @Override
    public String getId() {
        return this.plant.getId();
    }

    @Override
    public String getPlantName() {
        return this.plant.getPlantName();
    }

    @Override
    public String getSeedName() {
        return this.plant.getSeedName();
    }

    @Override
    public Collection<FuzzyStack> getSeedItems() {
        return this.seedItems;
    }

    @Override
    public final ItemStack getSeed() {
        ItemStack stack = this.getSeedItems().stream()
                .map(s -> s.toStack())
                .findFirst()
                .orElseGet(() -> new ItemStack(AgriItems.getInstance().AGRI_SEED));
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound().copy() : new NBTTagCompound();
        tag.setString(AgriNBT.SEED, this.getId());
        new PlantStats().writeToNBT(tag);
        stack.setTagCompound(tag);
        return stack;
    }

    @Override
    public String getInformation() {
        return this.plant.getDescription().toString();
    }

    @Override
    public double getSpreadChance() {
        return this.plant.getSpreadChance();
    }

    @Override
    public double getSpawnChance() {
        return this.plant.getSpawnChance();
    }

    @Override
    public double getGrassDropChance() {
        return this.plant.getGrassDropChance();
    }

    @Override
    public double getGrowthChanceBase() {
        return plant.getGrowthChance();
    }

    @Override
    public double getGrowthChanceBonus() {
        return plant.getGrowthBonus();
    }

    @Override
    public double getSeedDropChanceBase() {
        return plant.getSeedDropChance();
    }

    @Override
    public double getSeedDropChanceBonus() {
        return plant.getSeedDropBonus();
    }

    @Override
    public int getGrowthStages() {
        return this.plant.getGrowthStages();
    }

    public int getTextureCount() {
        return this.plant.getTexture().getTextureCount();
    }

    @Override
    public int getTier() {
        return this.plant.getTier();
    }

    @Override
    public void getPossibleProducts(Consumer<ItemStack> products) {
        getPossibleProductInfos().forEach(info -> products.accept(info.getStack()));
    }

    public List<PossibleProductInfo> getPossibleProductInfos() {
        List<AgriProduct> all = this.plant.getProducts().getAll();
        List<PossibleProductInfo> products = new ArrayList<>();
        collectPossibleProducts(all, products, true);
        collectPossibleProducts(all, products, false);
        return Collections.unmodifiableList(products);
    }

    private static void collectPossibleProducts(List<AgriProduct> all, List<PossibleProductInfo> products,
                                                boolean positiveChance) {
        for (AgriProduct product : all) {
            if ((product.getChance() > 0.0) != positiveChance) {
                continue;
            }
            product.toStack(FuzzyStack.class)
                    .map(FuzzyStack::toStack)
                    .filter(stack -> !stack.isEmpty())
                    .ifPresent(stack -> products.add(new PossibleProductInfo(stack, product)));
        }
    }

    public static final class PossibleProductInfo {
        private final ItemStack stack;
        private final double chance;
        private final int min;
        private final int max;
        @Nullable
        private final String id;

        private PossibleProductInfo(ItemStack stack, AgriProduct product) {
            this.stack = stack.copy();
            this.chance = product.getChance();
            this.min = product.getMin();
            this.max = product.getMax();
            this.id = product.getId();
        }

        public ItemStack getStack() {
            return stack.copy();
        }

        public double getChance() {
            return chance;
        }

        public int getMin() {
            return min;
        }

        public int getMax() {
            return max;
        }

        @Nullable
        public String getId() {
            return id;
        }
    }

    public static String formatProductChance(double rawChance) {
        if (!Double.isFinite(rawChance) || rawChance <= 0.0) {
            return "0%";
        }
        if (rawChance >= 1.0) {
            return "100%";
        }
        double percent = rawChance * 100.0;
        if (percent < 0.01) {
            return "<0.01%";
        }
        return BigDecimal.valueOf(Math.round(percent * 100.0), 2).stripTrailingZeros().toPlainString() + "%";
    }

    public static String formatProductAmount(int min, int max) {
        return min >= max ? Integer.toString(min) : min + "-" + max;
    }

    public static List<String> buildProductTooltipLines(PossibleProductInfo info) {
        String chance = info.getChance() <= 0.0
                ? "\u00a780% \u00a77(" + AgriCore.getTranslator().translate("agricraft_tooltip.productConditional") + ")"
                : "\u00a7e" + formatProductChance(info.getChance());
        return Arrays.asList(
                "\u00a77" + AgriCore.getTranslator().translate("agricraft_tooltip.productChance") + ": " + chance,
                "\u00a77" + AgriCore.getTranslator().translate("agricraft_tooltip.productAmount") + ": \u00a7f"
                        + formatProductAmount(info.getMin(), info.getMax()));
    }

    @Override
    public void getHarvestProducts(Consumer<ItemStack> products, IAgriCrop crop, IAgriStat stat, Random rand) {
        getHarvestProductsWithModifiers(products, rand, null, null);
    }

    public void getHarvestProductsWithModifiers(Consumer<ItemStack> products, Random rand,
                                                @javax.annotation.Nullable CropModifierStore persistent,
                                                @javax.annotation.Nullable CropModifierStore temporary) {
        List<AgriProduct> all = this.plant.getProducts().getAll();
        for (int i = 0; i < all.size(); i++) {
            AgriProduct product = all.get(i);
            double chance = CropModifierPipeline.evaluateProductChance(
                    product.getChance(), product.getId(), i, persistent, temporary);
            if (chance <= rand.nextDouble()) {
                continue;
            }
            int baseAmount = product.getAmount(rand);
            int amount = CropModifierPipeline.evaluateProductAmount(
                    baseAmount, product.getId(), i, persistent, temporary);
            if (amount <= 0) {
                continue;
            }
            Optional<FuzzyStack> resolved = product.toStack(FuzzyStack.class, 1);
            if (!resolved.isPresent()) {
                continue;
            }
            ItemStack prototype = resolved.get().toStack();
            if (prototype.isEmpty()) {
                continue;
            }
            int maxStack = Math.max(1, prototype.getMaxStackSize());
            int remaining = amount;
            while (remaining > 0) {
                int chunk = Math.min(remaining, maxStack);
                ItemStack stack = prototype.copy();
                stack.setCount(chunk);
                products.accept(stack);
                remaining -= chunk;
            }
        }
    }

    @Override
    public IGrowthRequirement getGrowthRequirement() {
        return growthRequirement;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public float getHeight(int meta) {
        return Constants.UNIT * 13;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public RenderMethod getRenderMethod() {
        switch (this.plant.getTexture().getRenderType()) {
            default:
            case HASH:
                return RenderMethod.HASHTAG;
            case CROSS:
                return RenderMethod.CROSSED;
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ResourceLocation getPrimaryPlantTexture(int growthStage) {
        int stages = getGrowthStages();
        return getPrimaryPlantTextureByFrame(AgriTexture.mapStageToTextureIndex(
                growthStage, stages, growthStage >= stages - 1, getTextureCount()));
    }

    public ResourceLocation getPrimaryPlantTextureByFrame(int frameIndex) {
        return new ResourceLocation(plant.getTexture().getPlantTextureByIndex(frameIndex));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ResourceLocation getSecondaryPlantTexture(int growthStage) {
        return null;
    }

    @Override
    public ResourceLocation getSeedTexture() {
        return new ResourceLocation(plant.getTexture().getSeedTexture());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public List<BakedQuad> getPlantQuads(IExtendedBlockState state, int growthStage, EnumFacing direction, Function<ResourceLocation, TextureAtlasSprite> textureToIcon) {
        //The quads returned from this method are added to the tessellator,
        // however the plant renderer directly adds them to the tessellator, so an empty list is returned
        if (textureToIcon instanceof ITessellator) {
            int textureCount = getTextureCount();
            Boolean visualMature = state != null && state.getUnlistedNames().contains(AgriProperties.CROP_MATURE)
                    ? state.getValue(AgriProperties.CROP_MATURE) : null;
            PlantRenderer.renderPlant((ITessellator) textureToIcon, this, growthStage, textureCount,
                    visualMature != null ? visualMature : growthStage >= textureCount - 1);
        }
        return Collections.emptyList();
    }

    public static List<FuzzyStack> initSeedItemsListJSON(AgriPlant plant) {
        final List<FuzzyStack> seeds = new ArrayList<>(plant.getSeedItems().size());
        plant.getSeedItems().stream()
                .map(i -> i.toStack(FuzzyStack.class))
                .filter(Optional::isPresent)
                .map(Optional::get)
                .forEach(seeds::add);
        if (seeds.isEmpty()) {
            seeds.add(new FuzzyStack(new ItemStack(AgriItems.getInstance().AGRI_SEED)));
        }
        return seeds;
    }

    public static IGrowthRequirement initGrowthRequirementJSON(AgriPlant plant) {

        IGrowthReqBuilder builder = new GrowthReqBuilder();

        if (plant == null) {
            return builder.build();
        }

        if (plant.getRequirement().getSoils().isEmpty()) {
            AgriCore.getLogger(Tags.MOD_ID).warn("Plant: \"{0}\" has no valid soils to plant on!", plant.getPlantName());
        }

        plant.getRequirement().getSoils().stream()
                .map(JsonSoil::new)
                .forEach(builder::addSoil);

        plant.getRequirement().getConditions().forEach(obj -> {
            final Optional<FuzzyStack> stack = obj.toStack(FuzzyStack.class);
            stack.ifPresent(fuzzyStack -> builder.addCondition(
                    new BlockCondition(
                            fuzzyStack,
                            new BlockRange(
                                    obj.getMinX(), obj.getMinY(), obj.getMinZ(),
                                    obj.getMaxX(), obj.getMaxY(), obj.getMaxZ()
                            )
                    )
            ));
        });

        builder.setMinLight(plant.getRequirement().getMinLight());
        builder.setMaxLight(plant.getRequirement().getMaxLight());

        return builder.build();

    }

    @Override
    public boolean equals(Object obj) {
        return (obj instanceof IAgriPlant) && (this.getId().equals(((IAgriPlant) obj).getId()));
    }

    @Override
    public int hashCode() {
        return this.getId().hashCode();
    }

}
