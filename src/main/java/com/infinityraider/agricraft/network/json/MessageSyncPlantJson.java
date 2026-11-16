package com.infinityraider.agricraft.network.json;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.json.AgriSaver;
import com.agricraft.agricore.plant.AgriPlant;
import com.google.common.collect.ImmutableList;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.misc.IAgriRegistry;
import com.infinityraider.agricraft.api.v1.plant.IAgriPlant;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonPlant;
import com.infinityraider.infinitylib.network.MessageBase;
import com.infinityraider.infinitylib.network.serialization.IMessageSerializer;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class MessageSyncPlantJson extends MessageBase<IMessage> {

    private AgriPlant plant;
    private int index;
    private int count;

    @SuppressWarnings("unused")
    public MessageSyncPlantJson() {
    }

    public MessageSyncPlantJson(AgriPlant plant, int index, int count) {
        this.plant = plant;
        this.index = index;
        this.count = count;
    }

    @Override
    public Side getMessageHandlerSide() {
        return Side.CLIENT;
    }

    @Override
    protected IMessage getReply(MessageContext ctx) {
        return null;
    }

    @Override
    protected void processMessage(MessageContext ctx) {

        if (this.count <= 0) {
            removePreviousRawPlants();
            AgriCore.getPlants().clearElements();
            saveCache();
            return;
        }

        if (this.index == 0) {
            removePreviousRawPlants();
            AgriCore.getPlants().clearElements();
        }

        if (this.plant == null) {
            AgriCore.getLogger("agricraft-net").warn("Received an empty plant synchronization entry.");
            return;
        }

        AgriCore.getPlants().replacePlant(plant);
        AgriCore.getLogger("agricraft-net").debug("Recieved Plant {0} ({1} of {2}).", plant.getPlantName(), index + 1, count);

        if (this.index == this.count - 1) {
            saveCache();
        }
    }

    private void removePreviousRawPlants() {
        IAgriRegistry<IAgriPlant> registry = AgriApi.getPlantRegistry();
        AgriCore.getPlants().getAll().stream()
                .map(AgriPlant::getId)
                .map(registry::get)
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .forEach(registry::remove);
    }

    private void saveCache() {
        final Path worldDir = CoreHandler.getJsonCacheDir().resolve(this.getServerId());
        AgriSaver.saveElements(worldDir, AgriCore.getPlants().getAll());
        AgriCore.getPlants().getAll().stream()
                .filter(AgriPlant::isEnabled)
                .map(JsonPlant::new)
                .forEach(plant -> {
                    IAgriRegistry<IAgriPlant> registry = AgriApi.getPlantRegistry();
                    registry.get(plant.getId()).ifPresent(registry::remove);
                    registry.add(plant);
                });
    }

    @Override
    protected List<IMessageSerializer> getNecessarySerializers() {
        return ImmutableList.of(new JsonSerializer<AgriPlant>());
    }

    @SideOnly(Side.CLIENT)
    public final String getServerId() {
        final ServerData data = Minecraft.getMinecraft().getCurrentServerData();
        if (data == null) {
            return Minecraft.getMinecraft().isIntegratedServerRunning() ? "integrated" : "unknown";
        }
        return "server_" + data.serverIP.replaceAll("\\.", "-").replaceAll(":", "_");
    }

}
