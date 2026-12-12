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
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of Rift: the crystal renderer, item model type, the screen and its packets. Icons live in our BC GUI atlas. */
public final class RiftClient {
    private RiftClient() {}

    public static void register(IEventBus modBus) {
        dev.restjack.draconicascension.export.client.HiddenExportWindow.register(modBus); // dev tool (#274): idle unless an export runs with --hidden
        ShapeExport.register(); // dev tool, idle unless run/client/shape-export.request exists
        dev.restjack.draconicascension.monitor.client.ScreenExport.register(); // dev tool, idle unless run/client/screen-export.request exists
        dev.restjack.draconicascension.showcase.client.DevShotClient.register(); // #409: /da devshot, idle until asked
        dev.restjack.draconicascension.bench.client.ClientBench.register(); // dev tool (#223): only with -Ddraconicascension.bench=true
        dev.restjack.draconicascension.bench.client.ClientSmoke.register(); // dev tool (#384): only with -Ddraconicascension.smoke=true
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
        dev.restjack.draconicascension.client.JsonNetClient.send(pos, msg, RiftNet.Up.TYPE, RiftNet.Up::new);
    }
}
