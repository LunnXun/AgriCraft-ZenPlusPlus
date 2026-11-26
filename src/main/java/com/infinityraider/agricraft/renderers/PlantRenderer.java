package com.infinityraider.agricraft.renderers;

import com.agricraft.agricore.plant.AgriTexture;
import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.agricraft.reference.Constants;
import com.infinityraider.infinitylib.render.tessellation.ITessellator;
import javax.annotation.Nonnull;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public abstract class PlantRenderer {

    public static void renderPlant(@Nonnull ITessellator tessellator, @Nonnull IAgriPlant plant, int growthStage) {
        int stages = plant.getGrowthStages();
        boolean mature = growthStage >= stages - 1;
        if (plant instanceof JsonPlant) {
            int frames = ((JsonPlant) plant).getTextureCount();
            renderPlant(tessellator, plant, AgriTexture.mapStageToTextureIndex(growthStage, stages, mature, frames), frames, mature);
        } else {
            renderPlant(tessellator, plant, growthStage, stages, mature);
        }
    }

    public static void renderPlant(@Nonnull ITessellator tessellator, @Nonnull IAgriPlant plant,
                                   int renderStage, int totalRenderStages, boolean mature) {
        TextureAtlasSprite iconA = tessellator.getIcon(plant instanceof JsonPlant
                ? ((JsonPlant) plant).getPrimaryPlantTextureByFrame(renderStage) : plant.getPrimaryPlantTexture(renderStage));
        TextureAtlasSprite iconB = tessellator.getIcon(plant.getSecondaryPlantTexture(renderStage));

        if (iconA == null) {
            iconB = Minecraft.getMinecraft().getTextureMapBlocks().getMissingSprite();
        }

        if (iconB == null) {
            iconB = Minecraft.getMinecraft().getTextureMapBlocks().getMissingSprite();
        }

        if (iconA != null) {
            switch (plant.getRenderMethod()) {
                case CROSSED:
                    renderCrossPattern(tessellator, iconA, 0);
                    break;
                case HASHTAG:
                    renderHashTagPattern(tessellator, iconA, 0);
                    break;
                case STEM:
                    renderStemPlant(tessellator, iconA, iconB, renderStage, totalRenderStages, mature);
                    break;
                case TALL_CROSSED:
                    renderCrossPattern(tessellator, iconA, 0);
                    if (iconB != null) {
                        renderCrossPattern(tessellator, iconA, 1);
                    }
                    break;
                case TALL_HASHTAG:
                    renderHashTagPattern(tessellator, iconA, 0);
                    if (iconB != null) {
                        renderHashTagPattern(tessellator, iconA, 1);
                    }
                    break;
            }
        }
    }

    private static void renderHashTagPattern(ITessellator tessellator, TextureAtlasSprite icon, int layer) {
        int minY = 16 * layer;
        int maxY = 16 * (layer + 1);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.NORTH, icon, 4);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.EAST, icon, 4);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.NORTH, icon, 12);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.EAST, icon, 12);
    }

    // TODO: Find way to do without translations.
    private static void renderCrossPattern(ITessellator tessellator, TextureAtlasSprite icon, int layer) {
        int minY = 16 * layer;
        int maxY = 16 * (layer + 1);
        tessellator.pushMatrix();
        tessellator.translate(0.5f, 0, 0.5f);
        tessellator.rotate(45, 0, 1, 0);
        tessellator.translate(-0.5f, 0, -0.5f);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.NORTH, icon, 8);
        tessellator.drawScaledFaceDouble(0, minY, 16, maxY, EnumFacing.EAST, icon, 8);
        tessellator.popMatrix();
    }

    public static int computeStemRenderStage(int renderStage, int totalRenderStages, boolean mature) {
        return mature ? Constants.MATURE : Math.min(Constants.MATURE - 1,
                AgriTexture.mapStageToTextureIndex(renderStage, Math.max(1, totalRenderStages), false, Constants.MATURE + 1));
    }

    private static void renderStemPlant(ITessellator tessellator, TextureAtlasSprite vineIcon, TextureAtlasSprite fruitIcon,
                                        int renderStage, int totalRenderStages, boolean mature) {
        int stemStage = computeStemRenderStage(renderStage, totalRenderStages, mature);
        int translation = stemStage >= 6 ? 0 : 5 - stemStage;
        tessellator.pushMatrix();
        tessellator.translate(0, -Constants.UNIT * 2 * translation, 0);
        if (mature) {
            //render the vines
            renderStemPattern(tessellator, vineIcon);
            //render the block
            tessellator.drawScaledPrism(7, 0, 2, 11, 4, 6, fruitIcon);
            tessellator.drawScaledPrism(10, 0, 7, 14, 4, 11, fruitIcon);
            tessellator.drawScaledPrism(5, 0, 10, 9, 4, 14, fruitIcon);
            tessellator.drawScaledPrism(2, 0, 5, 6, 4, 9, fruitIcon);
        } else {
            //render the vines
            renderCrossPattern(tessellator, vineIcon, 0);
        }
        tessellator.popMatrix();
    }

    private static void renderStemPattern(ITessellator tessellator, TextureAtlasSprite icon) {
        int minY = 0;
        int maxY = 12;
        tessellator.drawScaledFaceDouble(-2, minY, 10, maxY, EnumFacing.NORTH, icon, 4);
        tessellator.drawScaledFaceDouble(6, minY, 18, maxY, EnumFacing.EAST, icon, 4);
        tessellator.drawScaledFaceDouble(6, minY, 18, maxY, EnumFacing.NORTH, icon, 12);
        tessellator.drawScaledFaceDouble(-2, minY, 10, maxY, EnumFacing.EAST, icon, 12);
    }

}
