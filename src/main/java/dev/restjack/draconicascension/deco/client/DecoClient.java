package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import dev.restjack.draconicascension.deco.LightShapeNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Client half of the decorative blocks: the trophy pedestal's item renderer, the crystal light shape picker and the
 * inside corners of joined blocks ({@link InnerCornerModel}, #221) and the energy trim corners ({@link TrimCornerModel}, #295);
 * the Decorative Crystal's picker and its renderer for the opt-in motion (#224).
 */
public final class DecoClient {
    private DecoClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Deco.PEDESTAL_TILE.get(), TrophyPedestalRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Deco.CRYSTAL_TILE.get(), DecoCrystalRenderer::new)); // #224
        modBus.addListener(InnerCornerModel::registerModels);
        modBus.addListener(InnerCornerModel::wrapModels);
        modBus.addListener(TrimCornerModel::registerModels); // #295
        modBus.addListener(TrimCornerModel::wrapModels);
        LightShapeNet.opener = (hand, pos, current, mode) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            ItemStack icon = hand != null ? mc.player.getItemInHand(hand).copyWithCount(1)
                    : new ItemStack(mc.level.getBlockState(pos).getBlock().asItem());
            mc.setScreen(new LightShapeScreen(icon, hand, pos, current, mode));
        };
        DecoCrystalNet.opener = (hand, pos, current) -> { // #224
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            ItemStack icon = hand != null ? mc.player.getItemInHand(hand).copyWithCount(1) : new ItemStack(Deco.CRYSTAL.get());
            mc.setScreen(new DecoCrystalScreen(icon, hand, pos, current));
        };
    }
}
