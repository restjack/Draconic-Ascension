package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.deco.CrystalLightBlock;
import dev.restjack.draconicascension.deco.LightShapes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/** Jade line for crystal lights (normal and inverted): which of the 36 shapes it is. Read from the block state. Called from DAJade. */
final class DAJadeLight {
    private DAJadeLight() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "light_shape");

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CrystalLightBlock.class);
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var state = accessor.getBlockState();
            if (!state.hasProperty(CrystalLightBlock.SHAPE)) return;
            tooltip.add(Component.translatable("tooltip.draconicascension.deco.shape",
                    Component.translatable(LightShapes.nameKey(state.getValue(CrystalLightBlock.SHAPE)))).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
