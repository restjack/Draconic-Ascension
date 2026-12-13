package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * Client half of the Rift Vault (job 19): the screen, the re-key confirm question, the renderer and the item renderer.
 * Run 2f: a vault item's tooltip in the vault screen adds its channel total ("channel total 2,048 in 2 slots").
 */
public final class VaultClient {
    private VaultClient() {}

    public static void register(IEventBus modBus) {
        // the look (run 2b): the placed vault and the item with its colour code
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(RiftVaults.TILE.get(), VaultRenderer::new));
        // #480: the body in the chunk mesh, so a vault shows past the renderer's 64 blocks
        modBus.addListener(VaultStaticModel::wrapModels);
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
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(VaultClient::tooltip);
        // #304: a scroll starts before any mod handles it (another mod's wheel tweak runs at a later priority)
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,
                (net.neoforged.neoforge.client.event.ScreenEvent.MouseScrolled.Pre e) -> {
                    if (e.getScreen() instanceof VaultScreen.Screen screen) screen.vault().wheel.scrollStarts();
                });
    }

    /** Over a vault slot: this slot's count and the channel's total of that item, in how many slots. */
    private static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        if (!(Minecraft.getInstance().screen instanceof VaultScreen.Screen screen)) return;
        if (!(screen.getSlotUnderMouse() instanceof dev.restjack.draconicascension.vault.VaultSlot vs) || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(e.getItemStack(), vs.getItem())) return;
        var menu = screen.getMenu();
        var key = menu.slotKey(vs.channelSlot);
        if (key == null) return;
        long total = 0;
        int slots = 0;
        for (int i = 0; i < menu.slotCount; i++)
            if (key.equals(menu.slotKey(i))) {
                total += menu.slotCount(i);
                slots++;
            }
        e.getToolTip().add(1, net.minecraft.network.chat.Component.translatable("screen.draconicascension.rift_vault.slot_total",
                NumberFormat.full(menu.slotCount(vs.channelSlot)), NumberFormat.full(total), slots)
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
