package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.deco.TrophyPedestalBlock;
import dev.restjack.draconicascension.deco.TrophyPedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Trophy Pedestal (#127): the shown item's name and the owner. Read from the block entity, which the
 * server already sends to clients for the renderer, so no server data provider. Called from DAJade.
 */
final class DAJadeTrophy {
    private DAJadeTrophy() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "trophy_pedestal");
    static final String K = "jade.draconicascension.trophy_pedestal.";

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, TrophyPedestalBlock.class);
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof TrophyPedestalTile t)) return;
            tooltip.add(t.item().isEmpty() ? Component.translatable(K + "empty").withStyle(ChatFormatting.GRAY)
                    : Component.translatable(K + "item", t.item().getHoverName()).withStyle(ChatFormatting.GRAY));
            if (!t.accessOwnerName().isEmpty())
                tooltip.add(Component.translatable(K + "owner", JadeText.fit(t.accessOwnerName(), JadeText.NAME_CHARS)).withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
