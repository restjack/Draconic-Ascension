package dev.restjack.draconicascension.quarry.client;

import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.quarry.QuarryMenu;
import dev.restjack.draconicascension.quarry.QuarryTile;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * Client half of the Crystal Quarry (#511): the controller's screen (the blocks are plain models), the area preview
 * (part 2) and the frame animation (part 3, {@link QuarryFrameFx}). Part 5: the info packets
 * ({@link dev.restjack.draconicascension.quarry.QuarryNet}): answers into the client's list, asks only when the server
 * has the channel.
 */
public final class QuarryClient {
    private QuarryClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Quarries.MENU.get(), (QuarryMenu m, net.minecraft.world.entity.player.Inventory i, net.minecraft.network.chat.Component t) -> new QuarryScreen.Screen(m, i, t)));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> QuarryPreview.render(e));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> QuarryCrystalBody.render(e)); // #555
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> QuarryGhost.render(e)); // #578
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> QuarryRingFx.render(e)); // #585
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            QuarryPreview.clear();
            QuarryFrameFx.clear();
            QuarryGhost.clear(); // #578
            dev.restjack.draconicascension.quarry.QuarryNet.forget();
            dev.restjack.draconicascension.quarry.QuarryMapNet.forget(); // #583
        });
        modBus.addListener((net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent e) -> {
            e.register(dev.restjack.draconicascension.quarry.QuarryNet.Info.TYPE, (payload, context) ->
                    dev.restjack.draconicascension.quarry.QuarryNet.heard(payload));
            e.register(dev.restjack.draconicascension.quarry.QuarryMapNet.Marks.TYPE, (payload, context) -> // #583
                    dev.restjack.draconicascension.quarry.QuarryMapNet.heard(payload));
        });
        // #583: only the JourneyMap plugin asks (it is never loaded without JourneyMap)
        dev.restjack.draconicascension.quarry.QuarryMapNet.sender = () -> {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection == null || !connection.hasChannel(dev.restjack.draconicascension.quarry.QuarryMapNet.Ask.TYPE)) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new dev.restjack.draconicascension.quarry.QuarryMapNet.Ask());
        };
        dev.restjack.draconicascension.quarry.QuarryNet.sender = ask -> {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection == null || !connection.hasChannel(dev.restjack.draconicascension.quarry.QuarryNet.Ask.TYPE)) return;
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(ask);
        };
        QuarryTile.clientFx = QuarryFrameFx.INSTANCE;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> QuarryFrameFx.clientTick());
    }
}
