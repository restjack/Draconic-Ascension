package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.pedestal.PedestalBlock;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/** Jade lines for the Advanced Dislocator Pedestal. Called from DAJade, so only with Jade installed. */
final class DAJadePedestal {
    private DAJadePedestal() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "dislocator_pedestal");
    private static final String KEY = "da_pedestal";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, PedestalTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, PedestalBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof PedestalTile t) data.put(KEY, t.jade());
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            String k = "jade.draconicascension.dislocator_pedestal.";
            long e = t.getLongOr("e", 0), m = Math.max(1, t.getLongOr("m", 1));
            tooltip.add(Component.literal(NumberFormat.shortNum(e) + " / " + NumberFormat.shortNum(m) + " OP (" + Math.round(100.0 * e / m) + "%)")
                    .withStyle(ChatFormatting.GOLD));
            int open = t.getIntOr("open", 0), loading = t.getIntOr("loading", 0);
            if (open > 0 || loading > 0) tooltip.add(Component.translatable(k + "portals", open, loading).withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable(k + "points", t.getIntOr("points", 0), t.getIntOr("spots", 0)).withStyle(ChatFormatting.GRAY));
            if (t.getBooleanOr("hold", false)) tooltip.add(Component.translatable(k + "hold").withStyle(ChatFormatting.GRAY));
            if (accessor.showDetails()) {
                int a = PedestalLogic.clamp(t.getIntOr("access", 1), 0, 2);
                tooltip.add(Component.translatable(k + "access", Component.translatable(k + "access." + PedestalLogic.ACCESS_KEYS[a]))
                        .withStyle(ChatFormatting.DARK_GRAY));
                if (!t.getStringOr("owner", "").isEmpty())
                    tooltip.add(Component.translatable(k + "owner", JadeText.fit(t.getStringOr("owner", ""), JadeText.NAME_CHARS)).withStyle(ChatFormatting.DARK_GRAY));
                if (!t.getStringOr("ch", "").isEmpty())
                    tooltip.add(Component.translatable(k + "channel", JadeText.fit(t.getStringOr("ch", ""), JadeText.NAME_CHARS)).withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
