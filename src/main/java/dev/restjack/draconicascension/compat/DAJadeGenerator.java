package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.generator.CompactGeneratorBlock;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.GeneratorLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/** Jade lines for the Compact Generator: OP stored, making, mode, fuel left, tank. Called from DAJade. */
final class DAJadeGenerator {
    private DAJadeGenerator() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "compact_generator");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, CompactGeneratorTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CompactGeneratorBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CompactGeneratorTile g)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", g.opStorage.getOPStored());
            t.putLong("m", g.opStorage.getMaxOPStored());
            t.putLong("r", g.rate.get());
            t.putInt("mode", g.modeIndex());
            t.putInt("rs", g.getRSMode().index);
            t.putLong("left", GeneratorLogic.secondsLeft(g.tuning(), g.tier(), g.modeIndex(), g.fuelOnHand()));
            if (GeneratorLogic.burnsFluid(g.tier())) {
                t.putString("fluid", g.tankFluid() == Fluids.EMPTY ? "" : BuiltInRegistries.FLUID.getKey(g.tankFluid()).toString());
                t.putInt("mb", g.tankAmountNow());
                t.putInt("cap", g.tankCapacity());
            }
            data.put("da_gen", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_gen");
            if (t.isEmpty()) return;
            long e = t.getLongOr("e", 0), m = Math.max(1, t.getLongOr("m", 1));
            tooltip.add(Component.literal(NumberFormat.shortNum(e) + " / " + NumberFormat.shortNum(m) + " OP (" + Math.round(100.0 * e / m) + "%)").withStyle(ChatFormatting.GOLD));
            int mode = GeneratorLogic.clamp(t.getIntOr("mode", GeneratorLogic.NORMAL), 0, 4);
            tooltip.add(Component.translatable("jade.draconicascension.compact_generator.rate", NumberFormat.shortNum(t.getLongOr("r", 0)),
                    Component.translatable("screen.draconicascension.compact_generator.mode." + GeneratorLogic.MODE_KEYS[mode])).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jade.draconicascension.compact_generator.fuel", GeneratorLogic.duration(t.getLongOr("left", 0))).withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (t.contains("mb")) {
                Identifier id = Identifier.tryParse(t.getStringOr("fluid", ""));
                var f = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getValue(id);
                Component name = f == null || f == Fluids.EMPTY ? Component.literal("-")
                        : new net.neoforged.neoforge.fluids.FluidStack(f, 1).getHoverName();
                tooltip.add(Component.translatable("jade.draconicascension.compact_generator.tank", name, NumberFormat.shortNum(t.getIntOr("mb", 0)),
                        NumberFormat.shortNum(t.getIntOr("cap", 0))).withStyle(ChatFormatting.AQUA));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
