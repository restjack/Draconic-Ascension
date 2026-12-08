package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.grinder.MobGrinderBlock;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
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

/** Jade lines for the Mob Grinder tiers: OP, state, zone and Looting, XP tank. Called from DAJade. */
final class DAJadeGrinder {
    private DAJadeGrinder() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "mob_grinder");
    private static final String[] STATE_KEYS = {"idle", "running", "no_power", "off", "disabled"};

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, MobGrinderTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, MobGrinderBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof MobGrinderTile g)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", g.opStorage.getOPStored());
            t.putLong("m", g.opStorage.getMaxOPStored());
            t.putInt("st", g.status.get());
            t.putInt("rs", g.getRSMode().index);
            t.putInt("zone", GrinderLogic.zoneWidth(g.size.get()));
            t.putInt("loot", GrinderLogic.looting(g.looting(), g.weaponLooting()));
            t.putInt("xp", g.xp());
            t.putInt("tank", g.tankSize());
            t.putLong("kills", g.kills.get());
            data.put("da_grinder", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_grinder");
            if (t.isEmpty()) return;
            long e = t.getLongOr("e", 0), m = Math.max(1, t.getLongOr("m", 1));
            tooltip.add(Component.literal(NumberFormat.full(e) + " / " + NumberFormat.full(m) + " OP (" + Math.round(100.0 * e / m) + "%)").withStyle(ChatFormatting.GOLD));
            int st = GrinderLogic.clamp(t.getIntOr("st", 0), 0, STATE_KEYS.length - 1);
            tooltip.add(Component.translatable("screen.draconicascension.mob_grinder.state." + STATE_KEYS[st]).withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            int z = t.getIntOr("zone", 1);
            tooltip.add(Component.translatable("jade.draconicascension.mob_grinder.zone", z + "x" + z + "x" + z,
                    GrinderLogic.roman(t.getIntOr("loot", 0))).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jade.draconicascension.mob_grinder.xp", NumberFormat.full(t.getIntOr("xp", 0)),
                    NumberFormat.full(t.getIntOr("tank", 0))).withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.translatable("jade.draconicascension.mob_grinder.kills", NumberFormat.full(t.getLongOr("kills", 0))).withStyle(ChatFormatting.DARK_GRAY));
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
