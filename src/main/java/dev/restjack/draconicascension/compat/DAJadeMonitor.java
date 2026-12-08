package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.monitor.CoreMonitor;
import dev.restjack.draconicascension.monitor.CoreMonitorLogic;
import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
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
 * Jade lines for the Core Monitor (#138): the screen's state word (or "Not linked"), the core's stored energy and flow,
 * the redstone output, and the owner with details. Every panel of a multi-panel screen says what the screen says (the
 * bottom-left panel holds the settings). Called from DAJade.
 */
final class DAJadeMonitor {
    private DAJadeMonitor() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "core_monitor");
    static final String KEY = "da_core_monitor";
    private static final String S = "screen.draconicascension.core_monitor.";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, TileCoreMonitor.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CoreMonitor.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof TileCoreMonitor panel)) return;
            TileCoreMonitor m = panel.originPanel();
            CompoundTag t = new CompoundTag();
            t.putBoolean("link", m.isLinked());
            double pct = m.fillPercent();
            t.putInt("word", CoreMonitorLogic.word(m.loaded.get(), m.coreActive.get(), m.stabilizersOk.get(), pct, m.alarmAt.get(),
                    m.input.get() - m.output.get()).ordinal());
            t.putBoolean("unl", pct < 0);
            t.putLong("e", m.stored.get());
            t.putLong("m", m.capacity.get());
            t.putLong("in", m.input.get());
            t.putLong("out", m.output.get());
            t.putInt("rs", m.redstoneMode.get());
            t.putString("owner", m.accessOwnerName() == null ? "" : m.accessOwnerName());
            data.put(KEY, t);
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
            if (!t.getBooleanOr("link", false)) {
                tooltip.add(StatusBox.paint(Component.translatable(S + "link.none"), StatusState.STOPPED));
            } else {
                CoreMonitorLogic.Word[] words = CoreMonitorLogic.Word.values();
                CoreMonitorLogic.Word w = words[Math.max(0, Math.min(words.length - 1, t.getIntOr("word", 0)))];
                tooltip.add(StatusBox.paint(Component.translatable(w.key), w.state));
                if (!t.getBooleanOr("unl", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
                tooltip.add(JadeLines.flow(t.getLongOr("in", 0), t.getLongOr("out", 0)));
            }
            Component rs = JadeLines.redstoneOutput(RedstoneOutput.MONITOR, RedstoneOutput.MONITOR.load(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
