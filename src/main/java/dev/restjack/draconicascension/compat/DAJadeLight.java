package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.deco.CrystalLightBlock;
import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.LightMode;
import dev.restjack.draconicascension.deco.PillarLanternBlock;
import dev.restjack.draconicascension.deco.RiftLampBlock;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.deco.LightShapes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the decorative lights, read from the block state. Called from DAJade. Crystal lights: which of the 36
 * shapes it is. Crystal lights, Rift lamps and crystal lanterns (#129): "Redstone: With signal" unless Always on.
 */
final class DAJadeLight {
    private DAJadeLight() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "light_shape");
    static final Identifier MODE_UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "light_mode");
    static final Identifier LEVEL_UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "light_level");

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CrystalLightBlock.class);
        r.registerBlockComponent(Mode.INSTANCE, CrystalLightBlock.class);
        r.registerBlockComponent(Mode.INSTANCE, RiftLampBlock.class);
        r.registerBlockComponent(Mode.INSTANCE, PillarLanternBlock.class);
        r.registerBlockComponent(Level.INSTANCE, Block.class); // every decorative block that gives light (#152)
    }

    /** #152: "Light: 7" on every decorative block that gives light now (walls, fences, trim, rune stone, lights...). */
    enum Level implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var state = accessor.getBlockState();
            var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if (!id.getNamespace().equals(DraconicAscension.MODID) || !Deco.ALL.containsKey(id.getPath())) return;
            int light = state.getLightEmission();
            if (light > 0) tooltip.add(Component.translatable("tooltip.draconicascension.deco.light_level", light).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return LEVEL_UID; }
    }

    /** #129: the redstone mode, same words as the screens (STYLE-GUIDE, "Redstone control"); nothing for Always on. */
    enum Mode implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var state = accessor.getBlockState();
            if (!state.hasProperty(LightMode.MODE)) return;
            LightMode mode = state.getValue(LightMode.MODE);
            if (mode == LightMode.ALWAYS_ON) return;
            tooltip.add(Component.translatable(RedstoneControl.LINE, Component.translatable(mode.control.key())).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return MODE_UID; }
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
