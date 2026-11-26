/*
 */
package com.agricraft.agricore.plant;

import com.agricraft.agricore.core.AgriCore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 *
 * @author RlonRyan
 */
public class AgriTexture {

    public static final int MAX_PLANT_TEXTURES = 64;

    private AgriRenderType render_type = AgriRenderType.HASH;
    private String seed_texture = "minecraft:items/seeds_wheat";

    private String[] plant_textures = new String[]{
        "minecraft:blocks/wheat_stage_0",
        "minecraft:blocks/wheat_stage_1",
        "minecraft:blocks/wheat_stage_2",
        "minecraft:blocks/wheat_stage_3",
        "minecraft:blocks/wheat_stage_4",
        "minecraft:blocks/wheat_stage_5",
        "minecraft:blocks/wheat_stage_6",
        "minecraft:blocks/wheat_stage_7"
    };

    // GSON Tricker
    public AgriTexture() {
    }

    public AgriTexture(AgriRenderType render_type, String seed_texture, String[] plant_textures) {

        this.render_type = render_type;
        this.seed_texture = seed_texture;

        this.plant_textures = Arrays.copyOf(plant_textures, plant_textures.length);

    }

    public AgriRenderType getRenderType() {
        return render_type;
    }

    public String getSeedTexture() {
        return seed_texture;
    }
    
    public int getGrowthStages() {
        return plant_textures.length;
    }

    public int getTextureCount() {
        return plant_textures.length;
    }

    public List<String> getAllTextures() {
        final List<String> tex = new ArrayList<>(plant_textures.length + 1);
        tex.addAll(Arrays.asList(plant_textures));
        tex.add(seed_texture);
        return tex;
    }

    public String[] getPlantTextures() {
        return Arrays.copyOf(plant_textures, plant_textures.length);
    }

    public String getPlantTexture(int stage) {
        return getPlantTextureByIndex(stage);
    }

    public String getPlantTextureByIndex(int index) {
        if (this.plant_textures.length == 0) {
            return "";
        }
        int clamped = Math.max(0, Math.min(index, this.plant_textures.length - 1));
        return this.plant_textures[clamped];
    }

    public static int mapStageToTextureIndex(int stage, int totalStages, boolean mature, int textureCount) {
        if (textureCount <= 1) {
            return 0;
        }
        if (mature || totalStages <= 1 || stage >= totalStages - 1) {
            return textureCount - 1;
        }
        if (stage <= 0) {
            return 0;
        }
        int mapped = (int) Math.floor((double) stage * (textureCount - 1) / (totalStages - 1));
        return Math.max(0, Math.min(textureCount - 1, mapped));
    }

    public boolean validate() {
        if (render_type == null || plant_textures == null || plant_textures.length < 1 || plant_textures.length > MAX_PLANT_TEXTURES) {
            AgriCore.getCoreLogger().debug("Invalid AgriTexture! Expected a render type and 1 to " + MAX_PLANT_TEXTURES + " growth textures.");
            return false;
        }
        if (!AgriCore.getValidator().isValidTexture(seed_texture)) {
            AgriCore.getCoreLogger().debug("Invalid AgriTexture! Invalid Seed Texture: \"{0}\"!", seed_texture);
            return false;
        }
        for (String texture : plant_textures) {
            if (!AgriCore.getValidator().isValidTexture(texture)) {
                AgriCore.getCoreLogger().debug("Invalid AgriTexture! Invalid Plant Texture: \"{0}\"!", texture);
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder().append("Icon Set:\n");
        sb.append("\t- Seed Texture: ").append(this.seed_texture).append("\n");
        sb.append("\t- Render Type: ").append(this.render_type).append("\n");
        sb.append("\t- Supported Number of Growth Stages:").append(this.plant_textures.length).append("\n");
        sb.append("\t- Plant Textures:\n");
        for (int i = 0; i < this.plant_textures.length; i++) {
            sb.append("\t\t- ").append(i).append(" : ").append(this.plant_textures[i]).append("\n");
        }
        return sb.toString();
    }

}
