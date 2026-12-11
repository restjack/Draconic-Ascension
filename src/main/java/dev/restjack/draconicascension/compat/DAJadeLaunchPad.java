package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.launchpad.LaunchConfig;
import dev.restjack.draconicascension.launchpad.LaunchMath;
import dev.restjack.draconicascension.launchpad.LaunchPadBlock;
import dev.restjack.draconicascension.launchpad.LaunchPadTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Launch Pad (#357): state ("Ready" or "No power"), stored energy, then the strength step it launches
 * at now (the redstone one while it has a signal) and the angle with the way it faces. Called from DAJade.
 * <p>
 * Runs after Jade's own energy line (as the Vault Terminal's, #299), so it can take that FE bar out.
 */
final class DAJadeLaunchPad {
    private DAJadeLaunchPad() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "launch_pad");
    static final String KEY = "da_launch_pad";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, LaunchPadTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, LaunchPadBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof LaunchPadTile t)) return;
            LaunchMath.Tuning u = LaunchConfig.tuning();
            BlockState s = accessor.getBlockState();
            int steps = LaunchMath.steps(u, t.tier());
            int signal = accessor.getLevel().getBestNeighborSignal(accessor.getPosition());
            CompoundTag c = new CompoundTag();
            c.putLong("e", t.energy.getOPStored());
            c.putLong("m", t.energy.getMaxOPStored());
            c.putBoolean("cr", t.creative());
            c.putBoolean("ok", t.canPay(LaunchMath.cost(u, t.tier(), t.creative())));
            c.putInt("step", s.hasProperty(LaunchPadBlock.STRENGTH) ? LaunchMath.effectiveStep(s.getValue(LaunchPadBlock.STRENGTH), signal, steps) : 1);
            c.putInt("steps", steps);
            c.putBoolean("rs", signal > 0);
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
            tooltip.add(Component.translatable(ok ? "jade.draconicascension.launch_pad.ready" : "jade.draconicascension.launch_pad.no_power")
                    .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (!t.getBooleanOr("cr", false)) tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            int step = t.getIntOr("step", 1), steps = t.getIntOr("steps", 1);
            tooltip.add(Component.translatable(t.getBooleanOr("rs", false) ? "jade.draconicascension.launch_pad.strength_redstone"
                    : "jade.draconicascension.launch_pad.strength", step, steps).withStyle(ChatFormatting.AQUA));
            BlockState s = accessor.getBlockState();
            if (s.hasProperty(LaunchPadBlock.ANGLE)) {
                Direction f = s.getValue(LaunchPadBlock.FACING);
                int deg = LaunchMath.degrees(s.getValue(LaunchPadBlock.ANGLE));
                tooltip.add(deg == 90 ? Component.translatable("jade.draconicascension.launch_pad.angle_up").withStyle(ChatFormatting.AQUA)
                        : Component.translatable("jade.draconicascension.launch_pad.angle", deg,
                        Component.translatable("ui.draconicascension.sides.face." + f.getSerializedName())).withStyle(ChatFormatting.AQUA));
            }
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
