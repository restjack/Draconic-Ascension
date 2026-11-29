package dev.restjack.draconicascension.rift.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftNet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of Rift: the crystal renderer, item model type, the screen and its packets. Icons live in our BC GUI atlas. */
public final class RiftClient {
    private RiftClient() {}

    public static void register(IEventBus modBus) {
        ShapeExport.register(); // dev tool, idle unless run/client/shape-export.request exists
        dev.restjack.draconicascension.monitor.client.ScreenExport.register(); // dev tool, idle unless run/client/screen-export.request exists
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(RiftContent.CRYSTAL_TILE.get(), RiftRenderer::new));
        modBus.addListener((RegisterSpecialModelRendererEvent e) -> e.register(Identifier.fromNamespaceAndPath(MODID, "rift_crystal"), RiftItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(RiftNet.Down.TYPE, (payload, context) -> {
            JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
            var mc = Minecraft.getInstance();
            if (mc.screen instanceof RiftScreen screen) screen.receive(msg);
        }));
        dev.restjack.draconicascension.rift.RiftCrystalTile.clientTick = t -> RiftBeamFX.update(t); // lambda, not RiftBeamFX::update: a method ref loads the class (and DE's CrystalFXBase) during mod loading, which made DE read its equipment config too early and crash
        dev.restjack.draconicascension.rift.RiftCrystalTile.clientGone = t -> RiftBeamFX.forget(t);
        RiftContent.openScreen = pos -> Minecraft.getInstance().setScreen(new RiftScreen(pos));
    }

    static void send(BlockPos pos, JsonObject msg) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(RiftNet.Up.TYPE)) return;
        msg.addProperty("x", pos.getX());
        msg.addProperty("y", pos.getY());
        msg.addProperty("z", pos.getZ());
        if (net.minecraft.client.Minecraft.getInstance().getConnection() == null) return; // no server (dev screen export)
        ClientPacketDistributor.sendToServer(new RiftNet.Up(msg.toString()));
    }
}
