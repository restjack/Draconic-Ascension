package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusBox;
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
            t.putString("zs", dev.restjack.draconicascension.ui.BoxPicker.size(g.radius())); // #126: the box, "11x7x11"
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
            // #138: the screen's state first, in its colour and icon, then stored, key values, redstone
            int st = t.getIntOr("st", GrinderLogic.ST_IDLE), rsCode = t.getIntOr("rs", 0); // #497: a Control stop in the Control panel's words
            tooltip.add(StatusBox.paint(Component.translatable(GrinderLogic.lineKey(st, rsCode)), GrinderLogic.lineState(st, rsCode)));
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            tooltip.add(Component.translatable("jade.draconicascension.mob_grinder.zone", t.getStringOr("zs", "?"),
                    GrinderLogic.roman(t.getIntOr("loot", 0))).withStyle(ChatFormatting.GRAY));
            tooltip.add(JadeLines.xp(t.getIntOr("xp", 0), t.getIntOr("tank", 0)));
            tooltip.add(Component.translatable("screen.draconicascension.mob_grinder.stat.kills", NumberFormat.shortNum(t.getLongOr("kills", 0))).withStyle(ChatFormatting.DARK_GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
