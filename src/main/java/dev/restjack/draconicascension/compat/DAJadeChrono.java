package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.chrono.ChronoCrystalBlock;
import dev.restjack.draconicascension.chrono.ChronoTile;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Chrono Crystal (#512): the state (as the screen says it), what it speeds up and the power a tick
 * while it runs, OP stored (not on the Creative one); details: owner. #560: runs after Jade's own lines and takes its FE
 * bar out, so the energy shows once.
 */
final class DAJadeChrono {
    private DAJadeChrono() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chrono_crystal");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, ChronoTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, ChronoCrystalBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ChronoTile c)) return;
            CompoundTag t = new CompoundTag();
            t.putString("st", JadeLines.pack(c.statusLine()));
            t.putInt("mc", c.machines.get());
            t.putInt("gr", c.growing.get());
            t.putInt("x", c.multiplier());
            t.putLong("cost", c.costNow.get());
            t.putBoolean("cr", c.creative());
            t.putLong("e", c.opStorage.getOPStored());
            t.putLong("m", c.opStorage.getMaxOPStored());
            t.putString("owner", c.ownerName.get());
            t.putInt("rs", c.getRSMode().index);
            data.put("da_chrono", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_chrono");
            if (t.isEmpty()) return;
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // #560: the Stored line below says it (no second FE bar)
            var state = JadeLines.state(t.getStringOr("st", ""));
            if (state != null) tooltip.add(state);
            int mc = t.getIntOr("mc", 0), gr = t.getIntOr("gr", 0);
            if (mc + gr > 0) tooltip.add(Component.translatable("jade.draconicascension.chrono_crystal.targets", t.getIntOr("x", 1), mc, gr)
                    .withStyle(ChatFormatting.AQUA));
            boolean creative = t.getBooleanOr("cr", false);
            if (!creative) {
                if (t.getLongOr("cost", 0) > 0) tooltip.add(Component.translatable("jade.draconicascension.chrono_crystal.cost",
                        NumberFormat.opt(t.getLongOr("cost", 0))).withStyle(ChatFormatting.GRAY));
                tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            }
            Component rs = dev.restjack.draconicascension.ui.RedstoneButton.jadeLine(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }

        /** After Jade's own energy line (priority 1000), so it can be taken out (as #299). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
