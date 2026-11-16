package com.infinityraider.agricraft.network.json;

import com.agricraft.agricore.core.AgriCore;
import com.agricraft.agricore.json.AgriSaver;
import com.agricraft.agricore.plant.AgriSoil;
import com.google.common.collect.ImmutableList;
import com.infinityraider.agricraft.api.v1.AgriApi;
import com.infinityraider.agricraft.api.v1.misc.IAgriRegistry;
import com.infinityraider.agricraft.api.v1.soil.IAgriSoil;
import com.infinityraider.agricraft.core.CoreHandler;
import com.infinityraider.agricraft.core.JsonSoil;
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

public class MessageSyncSoilJson extends MessageBase<IMessage> {

    private AgriSoil soil;
    private int index;
    private int count;

    @SuppressWarnings("unused")
    public MessageSyncSoilJson() {
    }

    public MessageSyncSoilJson(AgriSoil soil, int index, int count) {
        this.soil = soil;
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
            removePreviousRawSoils();
            AgriCore.getSoils().clearElements();
            saveCache();
            return;
        }

        if (this.index == 0) {
            removePreviousRawSoils();
            AgriCore.getSoils().clearElements();
        }

        if (this.soil == null) {
            AgriCore.getLogger("agricraft-net").warn("Received an empty soil synchronization entry.");
            return;
        }

        AgriCore.getSoils().addSoil(soil);
        AgriCore.getLogger("agricraft-net").debug("Recieved Soil {0} ({1} of {2}).", soil.getName(), index + 1, count);

        if (this.index == this.count - 1) {
            saveCache();
        }
    }

    private void removePreviousRawSoils() {
        IAgriRegistry<IAgriSoil> registry = AgriApi.getSoilRegistry();
        AgriCore.getSoils().getAll().stream()
                .map(AgriSoil::getId)
                .map(registry::get)
                .filter(java.util.Optional::isPresent)
                .map(java.util.Optional::get)
                .forEach(registry::remove);
    }

    private void saveCache() {
        final Path worldDir = CoreHandler.getJsonCacheDir().resolve(this.getServerId());
        AgriSaver.saveElements(worldDir, AgriCore.getSoils().getAll());
        AgriCore.getSoils().getAll().stream()
                .filter(AgriSoil::isEnabled)
                .map(JsonSoil::new)
                .forEach(soil -> {
                    IAgriRegistry<IAgriSoil> registry = AgriApi.getSoilRegistry();
                    registry.get(soil.getId()).ifPresent(registry::remove);
                    registry.add(soil);
                });
    }

    @Override
    protected List<IMessageSerializer> getNecessarySerializers() {
        return ImmutableList.of(new JsonSerializer<AgriSoil>());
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
