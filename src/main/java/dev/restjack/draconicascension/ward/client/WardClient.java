package dev.restjack.draconicascension.ward.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ward.WardCrystals;
import dev.restjack.draconicascension.ward.WardNet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of the Ward Crystal: renderer, item model type, the screen and its packets. Icons live in our BC GUI atlas. */
public final class WardClient {
    private WardClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(WardCrystals.TILE.get(), WardRenderer::new));
        modBus.addListener((RegisterSpecialModelRendererEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(MODID, "ward_crystal"), WardItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(WardNet.Down.TYPE, (payload, context) -> {
            JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
            if (Minecraft.getInstance().screen instanceof WardScreen screen) screen.receive(msg);
        }));
        WardCrystals.openScreen = pos -> Minecraft.getInstance().setScreen(new WardScreen(pos));
    }

    static void send(BlockPos pos, JsonObject msg) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(WardNet.Up.TYPE)) return;
        msg.addProperty("x", pos.getX());
        msg.addProperty("y", pos.getY());
        msg.addProperty("z", pos.getZ());
        if (net.minecraft.client.Minecraft.getInstance().getConnection() == null) return; // no server (dev screen export)
        ClientPacketDistributor.sendToServer(new WardNet.Up(msg.toString()));
    }
}
