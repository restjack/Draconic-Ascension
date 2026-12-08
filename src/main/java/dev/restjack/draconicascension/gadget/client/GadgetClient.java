package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.client.JsonNetClient;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client half of the gadgets: screens, their packets, the magnet's area box. Icons come from the shared GUI atlas. */
public final class GadgetClient {
    private GadgetClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(GadgetNet.Down.TYPE, (payload, context) ->
                JsonNetClient.down(payload.json(), "Gadget screen state", msg -> {
                    if (Minecraft.getInstance().screen instanceof GadgetScreen screen) screen.receive(msg);
                })));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(Gadgets.TILE_MAGNET.get(), MagnetRenderer::new);
            e.registerBlockEntityRenderer(Gadgets.TILE_CORE.get(), CoreRenderer::new);
        });
        Gadgets.openScreen = pos -> {
            var level = Minecraft.getInstance().level;
            if (level == null) return;
            var be = level.getBlockEntity(pos);
            if (be instanceof CompactCoreTile) Minecraft.getInstance().setScreen(new GadgetScreen(new CompactCoreView(pos)));
            else if (be instanceof MagnetTile) Minecraft.getInstance().setScreen(new GadgetScreen(new MagnetView(pos)));
            else if (be instanceof dev.restjack.draconicascension.sensor.SensorTile) Minecraft.getInstance().setScreen(new GadgetScreen(new SensorView(pos))); // job 09
            else if (be instanceof dev.restjack.draconicascension.weave.WeaveTile) Minecraft.getInstance().setScreen(new GadgetScreen(new WeaveView(pos))); // #80
        };
    }

    static void send(BlockPos pos, JsonObject msg) {
        JsonNetClient.send(pos, msg, GadgetNet.Up.TYPE, GadgetNet.Up::new);
    }
}
