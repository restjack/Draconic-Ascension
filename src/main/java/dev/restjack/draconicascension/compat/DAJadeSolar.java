package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.solar.SolarCrystalBlock;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusBox;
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

/**
 * Jade lines for the Solar Crystal (#112): stored, the state and output, redstone, and the comparator level (the screen
 * shows the comparator only in its energy bar tooltip). Same lang keys as the screen. Called from DAJade.
 */
final class DAJadeSolar {
    private DAJadeSolar() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "solar_crystal");
    private static final String S = "screen.draconicascension.solar_crystal.";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, SolarCrystalTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, SolarCrystalBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof SolarCrystalTile s)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", s.stored());
            t.putLong("m", s.capacity());
            t.putLong("out", s.output.get());
            t.putInt("st", s.status.get());
            t.putInt("rs", s.redstone.get());
            t.putInt("cmp", s.comparator());
            data.put("da_solar", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_solar");
            if (t.isEmpty()) return;
            // state first, then stored (#138)
            int st = SolarLogic.clamp(t.getIntOr("st", SolarLogic.IDLE), 0, SolarLogic.STATUS_KEYS.length - 1);
            int rsCode = t.getIntOr("rs", 0); // #487: a redstone stop as the Control panel says it
            tooltip.add(StatusBox.paint(Component.translatable(SolarLogic.stateKey(st, rsCode)), SolarLogic.statusState(st, rsCode)));
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            tooltip.add(Component.translatable(S + "output", NumberFormat.shortNum(t.getLongOr("out", 0))).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(S + "comparator", t.getIntOr("cmp", 0)).withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
