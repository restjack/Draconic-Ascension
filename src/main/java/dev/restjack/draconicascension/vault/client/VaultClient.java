package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Client half of the Rift Vault (job 19): the screen and the re-key confirm question. */
public final class VaultClient {
    private VaultClient() {}

    public static void register(IEventBus modBus) {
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
