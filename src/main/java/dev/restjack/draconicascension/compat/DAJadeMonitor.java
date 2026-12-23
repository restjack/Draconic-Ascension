package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.monitor.CoreMonitor;
import dev.restjack.draconicascension.monitor.CoreMonitorLogic;
import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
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
 * Jade lines for the Monitor (#138; the Rift Meter merged in, #107): the screen's state word (or "Not linked"), the
 * stored energy and flow of what it watches, the Rift channel (in its colour) on a Monitor set to Rift, the redstone
 * output, and the owner with details. Every panel of a multi-panel screen says what the screen says (the
 * bottom-left panel holds the settings). Called from DAJade.
 */
final class DAJadeMonitor {
    private DAJadeMonitor() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "core_monitor");
    static final String KEY = "da_core_monitor";
    private static final String S = "screen.draconicascension.core_monitor.";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, TileCoreMonitor.class);
        r.registerBlockDataProvider(LimitData.INSTANCE, com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore.class); // #649
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CoreMonitor.class);
        r.registerBlockComponent(LimitTip.INSTANCE, com.brandon3055.draconicevolution.blocks.machines.EnergyCore.class); // #649
    }

    static final Identifier LIMITS_UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "core_limits");
    static final String LIMITS_KEY = "da_core_limits";

    /** #649: an Energy Core's rate limits set from a Monitor (they are saved on the core), so the core says why it moves less. */
    enum LimitData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore core)
                    || !dev.restjack.draconicascension.monitor.CoreLimits.any(core)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("in", core.limitIn.get());
            t.putLong("out", core.limitOut.get());
            t.putInt("res", core.reserve.get());
            data.put(LIMITS_KEY, t);
        }

        @Override
        public Identifier getUid() { return LIMITS_UID; }
    }

    /** "Limited: in 10k OP/t, out none, reserve 50%" */
    enum LimitTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(LIMITS_KEY);
            if (t.isEmpty()) return;
            tooltip.add(Component.translatable(S + "jade.limits", limit(t.getLongOr("in", 0)), limit(t.getLongOr("out", 0)),
                    t.getIntOr("res", 0)).withStyle(JadeLines.FLOW_COLOUR));
        }

        private static Component limit(long v) {
            return v > 0 ? Component.literal(dev.restjack.draconicascension.ui.NumberFormat.opt(v)) : Component.translatable(S + "jade.limits.none");
        }

        @Override
        public Identifier getUid() { return LIMITS_UID; }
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
            t.putInt("word", m.word().ordinal());
            if (m.watchesRift()) {
                t.putBoolean("rift", true);
                t.putString("ch", m.riftName.get());
                t.putInt("col", m.riftColour.get());
            }
            if (m.watchesReactor()) { // #15: field, temperature, fuel
                t.putBoolean("reactor", true);
                t.putDouble("rf", m.reactorField.get());
                t.putDouble("rt", m.reactorTemp.get());
                t.putDouble("ru", m.reactorFuel.get());
            }
            t.putBoolean("unl", pct < 0);
            t.putLong("e", m.stored.get());
            t.putLong("m", m.capacity.get());
            t.putLong("in", m.input.get());
            t.putLong("out", m.output.get());
            t.putInt("rs", m.redstoneMode.get());
            t.putInt("ars", m.alarmRedstone.get());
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
            boolean rift = t.getBooleanOr("rift", false);
            if (!t.getBooleanOr("link", false)) {
                tooltip.add(StatusBox.paint(Component.translatable(S + (rift ? "link.rift_none" : "link.none")), StatusState.STOPPED));
            } else {
                CoreMonitorLogic.Word[] words = CoreMonitorLogic.Word.values();
                CoreMonitorLogic.Word w = words[Math.max(0, Math.min(words.length - 1, t.getIntOr("word", 0)))];
                tooltip.add(StatusBox.paint(Component.translatable(w.key), w.state));
                if (t.getBooleanOr("reactor", false)) { // #15: field and temperature first, then saturation and what it gives
                    tooltip.add(Component.translatable(S + "jade.reactor", dev.restjack.draconicascension.ui.NumberFormat.percent(t.getDoubleOr("rf", 0)),
                            dev.restjack.draconicascension.monitor.ReactorWatch.temp(t.getDoubleOr("rt", 0)), dev.restjack.draconicascension.ui.NumberFormat.percent(t.getDoubleOr("ru", 0)))
                            .withStyle(JadeLines.STORED_COLOUR));
                    tooltip.add(Component.translatable(S + "jade.reactor_flow", dev.restjack.draconicascension.ui.NumberFormat.opt(t.getLongOr("in", 0)),
                            dev.restjack.draconicascension.ui.NumberFormat.opt(t.getLongOr("out", 0))).withStyle(JadeLines.FLOW_COLOUR));
                } else {
                    if (!t.getBooleanOr("unl", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
                    tooltip.add(JadeLines.flow(t.getLongOr("in", 0), t.getLongOr("out", 0)));
                }
                if (rift) tooltip.add(JadeLines.channel(Component.translatable(S + "jade.channel",
                        JadeText.fit(t.getStringOr("ch", "?"), JadeText.NAME_CHARS)), t.getIntOr("col", -1)));
            }
            // when the alarm works (#107, the Rift Meter's redstone control; hidden when Always on), then the output
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD, RedstoneControl.STANDARD.load(t.getIntOr("ars", 0)));
            if (rs != null) tooltip.add(rs);
            rs = JadeLines.redstoneOutput(RedstoneOutput.MONITOR, RedstoneOutput.MONITOR.load(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
