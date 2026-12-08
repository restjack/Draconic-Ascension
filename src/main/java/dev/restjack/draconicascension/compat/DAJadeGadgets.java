package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.compactcore.CompactCoreBlock;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.riftmagnet.MagnetBlock;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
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

/** Jade lines for the Compact Energy Core and the Rift Magnet (DA 1.4.0). Called from DAJade, so only with Jade installed. */
final class DAJadeGadgets {
    private DAJadeGadgets() {}

    static final Identifier CORE = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "compact_energy_core");
    static final Identifier MAGNET = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_magnet");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(CoreData.INSTANCE, CompactCoreTile.class);
        r.registerBlockDataProvider(MagnetData.INSTANCE, MagnetTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(CoreTip.INSTANCE, CompactCoreBlock.class);
        r.registerBlockComponent(MagnetTip.INSTANCE, MagnetBlock.class);
    }

    private static String op(long v) {
        return NumberFormat.shortNum(v);
    }

    enum CoreData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CompactCoreTile c)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", c.energy.getOPStored());
            t.putLong("m", c.energy.getMaxOPStored());
            t.putLong("in", c.inPerTick());
            t.putLong("out", c.outPerTick());
            int[] n = new int[3];
            for (Direction d : Direction.values()) n[c.side(d)]++;
            t.putIntArray("sides", n);
            t.putInt("rs", c.redstone());
            data.put("da_core", t);
        }

        @Override
        public Identifier getUid() { return CORE; }
    }

    enum CoreTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_core");
            if (t.isEmpty()) return;
            long e = t.getLongOr("e", 0), m = Math.max(1, t.getLongOr("m", 1));
            tooltip.add(Component.literal(op(e) + " / " + op(m) + " OP (" + Math.round(100.0 * e / m) + "%)").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("jade.draconicascension.compact_core.flow", op(t.getLongOr("in", 0)), op(t.getLongOr("out", 0)))
                    .withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails()) {
                int[] n = t.getIntArray("sides").orElse(new int[3]);
                if (n.length == 3) tooltip.add(Component.translatable("jade.draconicascension.compact_core.faces", n[0], n[1], n[2]).withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public Identifier getUid() { return CORE; }
    }

    enum MagnetData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof MagnetTile mg)) return;
            CompoundTag t = new CompoundTag();
            t.putString("state", mg.state());
            t.putLong("e", mg.energy.getOPStored());
            t.putLong("m", mg.energy.getMaxOPStored());
            t.putInt("xp", mg.xp());
            t.putInt("xpmax", MagnetTile.tankSize(mg.tier()));
            t.putInt("used", mg.usedSlots());
            t.putString("size", MagnetLogic.size(mg.radius()));
            t.putLong("vol", mg.volume());
            t.putLong("upkeep", mg.upkeep());
            if (mg.channel() != null) RiftApi.channels().view(mg.channel()).ifPresent(v -> t.putString("chan", v.name()));
            t.putBoolean("haschan", mg.channel() != null);
            t.putInt("rs", mg.redstone());
            data.put("da_magnet", t);
        }

        @Override
        public Identifier getUid() { return MAGNET; }
    }

    enum MagnetTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_magnet");
            if (t.isEmpty()) return;
            String state = t.getStringOr("state", "off");
            tooltip.add((state.equals("running") ? Component.translatable("screen.draconicascension.rift_magnet.sum.box", t.getStringOr("size", "?"), op(t.getLongOr("vol", 0)))
                            : Component.translatable("screen.draconicascension.rift_magnet.sum." + state))
                    .withStyle(state.equals("running") ? ChatFormatting.GREEN : ChatFormatting.RED));
            tooltip.add(Component.literal(op(t.getLongOr("e", 0)) + " / " + op(t.getLongOr("m", 0)) + " OP").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("jade.draconicascension.rift_magnet.store", t.getIntOr("used", 0), MagnetTile.SLOTS,
                    op(t.getIntOr("xp", 0)), op(t.getIntOr("xpmax", 0))).withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails())
                tooltip.add(Component.translatable("jade.draconicascension.rift_magnet.box", t.getStringOr("size", "?"), op(t.getLongOr("upkeep", 0))).withStyle(ChatFormatting.GRAY));
            if (accessor.showDetails() || t.getBooleanOr("haschan", false))
                tooltip.add(t.getBooleanOr("haschan", false)
                        ? Component.translatable("jade.draconicascension.rift_magnet.channel", JadeText.fit(t.getStringOr("chan", "?"), JadeText.NAME_CHARS)).withStyle(ChatFormatting.LIGHT_PURPLE)
                        : Component.translatable("jade.draconicascension.rift_magnet.cable").withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public Identifier getUid() { return MAGNET; }
    }
}
