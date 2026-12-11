package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.elevator.ElevatorBlock;
import dev.restjack.draconicascension.elevator.ElevatorConfig;
import dev.restjack.draconicascension.elevator.ElevatorMath;
import dev.restjack.draconicascension.elevator.ElevatorTile;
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
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Elevator Crystal (#358): state ("Ready" or "No power"), stored energy (not on Creative), then its
 * range and the floor limit. No target search here: Jade asks often, and a search only runs on a key press.
 * <p>
 * Runs after Jade's own energy line (as the Launch Pad's, #357), so it can take that FE bar out.
 */
final class DAJadeElevator {
    private DAJadeElevator() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "elevator_crystal");
    static final String KEY = "da_elevator";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, ElevatorTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, ElevatorBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ElevatorTile t)) return;
            ElevatorMath.Tuning u = ElevatorConfig.tuning();
            CompoundTag c = new CompoundTag();
            c.putLong("e", t.energy.getOPStored());
            c.putLong("m", t.energy.getMaxOPStored());
            c.putBoolean("cr", t.creative());
            c.putBoolean("ok", t.canPay(ElevatorMath.cost(u, t.tier(), t.creative())));
            c.putInt("range", ElevatorMath.range(u, t.tier()));
            c.putInt("floor", u.floor());
            data.put(KEY, c);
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
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // the line below says it
            boolean ok = t.getBooleanOr("ok", false);
            tooltip.add(Component.translatable(ok ? "jade.draconicascension.elevator_crystal.ready" : "jade.draconicascension.elevator_crystal.no_power")
                    .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (!t.getBooleanOr("cr", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            tooltip.add(Component.translatable("jade.draconicascension.elevator_crystal.range", t.getIntOr("range", 1), t.getIntOr("floor", 0))
                    .withStyle(ChatFormatting.AQUA));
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
