package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.celestial.CelestialBlock;
import dev.restjack.draconicascension.celestial.CelestialLogic;
import dev.restjack.draconicascension.celestial.CelestialTile;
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

/** Jade lines for the Celestial Manipulator tiers: OP, what it is doing, weather lock, time speed, owner. Called from DAJade. */
final class DAJadeCelestial {
    private DAJadeCelestial() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "celestial_manipulator");
    private static final String S = "screen.draconicascension.celestial.";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, CelestialTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CelestialBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CelestialTile c)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", c.opStorage.getOPStored());
            t.putLong("m", c.opStorage.getMaxOPStored());
            t.putInt("tier", c.tier());
            t.putBoolean("run", c.active.get());
            t.putInt("act", c.runAction.get());
            t.putInt("lock", c.lockIndex());
            t.putInt("ls", c.lockState.get());
            t.putInt("speed", c.speedIndex());
            t.putInt("ss", c.speedState.get());
            t.putInt("rs", c.rsModeIndex());
            t.putString("owner", c.ownerName.get());
            data.put("da_celestial", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_celestial");
            if (t.isEmpty()) return;
            long e = t.getLongOr("e", 0), m = Math.max(1, t.getLongOr("m", 1));
            tooltip.add(Component.literal(NumberFormat.shortNum(e) + " / " + NumberFormat.shortNum(m) + " OP (" + Math.round(100.0 * e / m) + "%)").withStyle(ChatFormatting.GOLD));
            if (t.getBooleanOr("run", false))
                tooltip.add(Component.translatable("jade.draconicascension.celestial.running", CelestialTile.label(t.getIntOr("act", -1))).withStyle(ChatFormatting.AQUA));
            int tier = t.getIntOr("tier", 1);
            if (CelestialLogic.hasLock(tier) && t.getIntOr("lock", 0) != CelestialLogic.LOCK_OFF) {
                int l = CelestialLogic.clamp(t.getIntOr("lock", 0), 0, 3);
                tooltip.add(Component.translatable("jade.draconicascension.celestial.lock", Component.translatable(S + "lock." + CelestialLogic.LOCK_KEYS[l]),
                        state(t.getIntOr("ls", 0))).withStyle(ChatFormatting.GRAY));
            }
            if (CelestialLogic.hasSpeed(tier) && t.getIntOr("speed", CelestialLogic.NORMAL_RATE) != CelestialLogic.NORMAL_RATE) {
                tooltip.add(Component.translatable("jade.draconicascension.celestial.speed", CelestialLogic.RATE_LABELS[CelestialLogic.rateIndex(t.getIntOr("speed", 3))] + "x",
                        state(t.getIntOr("ss", 0))).withStyle(ChatFormatting.GRAY));
            }
            int rs = CelestialLogic.clamp(t.getIntOr("rs", 0), 0, 3);
            if (rs != CelestialLogic.RS_OFF)
                tooltip.add(Component.translatable("jade.draconicascension.celestial.redstone", Component.translatable(S + "rs." + CelestialLogic.RS_KEYS[rs])).withStyle(ChatFormatting.GRAY));
            String owner = t.getStringOr("owner", "");
            if (!owner.isEmpty()) tooltip.add(Component.translatable("jade.draconicascension.celestial.owner", owner).withStyle(ChatFormatting.DARK_GRAY));
        }

        private static Component state(int s) {
            String k = switch (s) {
                case CelestialTile.ST_ON -> "on";
                case CelestialTile.ST_NO_POWER -> "no_power";
                case CelestialTile.ST_HELD -> "held";
                case CelestialTile.ST_CYCLE_OFF -> "cycle_off";
                case CelestialTile.ST_DISABLED -> "disabled";
                default -> "off";
            };
            return Component.translatable("jade.draconicascension.celestial.state." + k);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
