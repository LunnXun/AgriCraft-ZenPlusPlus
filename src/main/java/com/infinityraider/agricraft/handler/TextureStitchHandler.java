package com.infinityraider.agricraft.handler;

import com.infinityraider.agricraft.impl.v1.PluginHandler;
import com.infinityraider.agricraft.core.CoreHandler;
import com.agricraft.agricore.core.AgriCore;
import java.util.HashSet;
import java.util.Set;
import infinityraider.infinitylib.Tags;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.resource.VanillaResourceType;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = Tags.MOD_ID, value = Side.CLIENT)
public class TextureStitchHandler {
    private static final Set<ResourceLocation> stitched = new HashSet<>();
    private TextureStitchHandler() {
    }
    
    @SubscribeEvent(priority = EventPriority.LOWEST)
    @SuppressWarnings("unused")
    public static void onTextureStitch(TextureStitchEvent.Pre e) {
        stitched.clear();
        CoreHandler.loadTextures(texture -> {
            e.getMap().registerSprite(texture);
            stitched.add(texture);
        });
        PluginHandler.loadTextures(e.getMap()::registerSprite);
    }

    public static void finishStartup() {
        if (AgriCore.getPlants().getAll().stream()
                .flatMap(plant -> plant.getTexture().getAllTextures().stream())
                .map(ResourceLocation::new).anyMatch(texture -> !stitched.contains(texture))) {
            AgriCore.getLogger("agricraft-zenscript").info("Stitching textures introduced by plant scripts.");
            FMLClientHandler.instance().refreshResources(VanillaResourceType.MODELS);
        }
    }
}
