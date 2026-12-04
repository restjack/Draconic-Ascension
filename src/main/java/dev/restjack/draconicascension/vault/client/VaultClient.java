package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client half of the Rift Vault (job 19): the screen, the re-key confirm question, the renderer and the item renderer. */
public final class VaultClient {
    private VaultClient() {}

    public static void register(IEventBus modBus) {
        // the look (run 2b): the placed vault and the item with its colour code
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(RiftVaults.TILE.get(), VaultRenderer::new));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent e) ->
                e.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "rift_vault"),
                        VaultItemRenderer.Unbaked.MAP_CODEC));
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(RiftVaults.MENU.get(), VaultScreen.Screen::new));
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(VaultNet.Ask.TYPE, (payload, context) -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new ConfirmScreen(yes -> {
                ClientPacketDistributor.sendToServer(new VaultNet.Answer(payload.nonce(), yes));
                mc.setScreen(null);
            }, payload.title(), payload.body()));
        }));
    }
}
