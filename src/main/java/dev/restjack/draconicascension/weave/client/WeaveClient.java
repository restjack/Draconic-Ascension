package dev.restjack.draconicascension.weave.client;

import dev.restjack.draconicascension.weave.Weave;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client half of the Crystal Weave (#80): the renderer and the Binder strands (#188). The screen opens through the gadget screens (GadgetClient). */
public final class WeaveClient {
    private WeaveClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Weave.TILE.get(), WeaveRenderer::new));
        WeaveStrandsClient.register(modBus); // #188
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WeaveClient::tooltip);
    }

    /** #81: a Crystal Binder (#318: or a Weave Design Card) holding a Weave design says so: its name, sides and threads, and "keep my colours". */
    private static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        var list = e.getItemStack().get(Weave.DESIGNS.get()); // #318: the Binder's saved designs
        if (list != null) e.getToolTip().add(Component.translatable("tooltip.draconicascension.weave.designs",
                list.copyTag().getList("l").map(net.minecraft.nbt.ListTag::size).orElse(0), dev.restjack.draconicascension.weave.WeaveDesignCard.LIST_MAX)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        var data = e.getItemStack().get(Weave.DESIGN.get());
        if (data == null) return;
        var d = data.copyTag();
        String n = dev.restjack.draconicascension.weave.WeaveDesignCard.shownName(new dev.restjack.draconicascension.weave.WeaveDesignCardItem.Nbt(d)); // #318: a card's own name first
        var name = n.isEmpty() ? Component.translatable(d.getStringOr("b", "")) : Component.literal(n);
        e.getToolTip().add(Component.translatable("tooltip.draconicascension.weave.design", name, d.getIntOr("ns", 0), d.getIntOr("nt", 0))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (d.getBooleanOr("keep", false))
            e.getToolTip().add(Component.translatable("tooltip.draconicascension.weave.design.keep").withStyle(ChatFormatting.GRAY));
    }
}
