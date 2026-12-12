package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import dev.restjack.draconicascension.chaoscrop.ChaosCruxBlock;
import dev.restjack.draconicascension.chaoscrop.ChaosCruxTile;
import dev.restjack.draconicascension.chaoscrop.ChaosFeederBlock;
import dev.restjack.draconicascension.chaoscrop.ChaosFeederTile;
import dev.restjack.draconicascension.chaoscrop.CropConfig;
import dev.restjack.draconicascension.chaoscrop.CropLogic;
import dev.restjack.draconicascension.chaoscrop.PlanterState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Chaos crop: the Chaos Crux (OP, harvest progress, time left, starved), the Chaos Planter Feeder (OP,
 * which planter it feeds, starved) and an AgriTech planter growing Chaos Seeds (progress, which feeder feeds it, that
 * fertilizer does nothing).
 * Plain DA and Minecraft types only, so this is safe without Mystical Agriculture or AgriTech. Called from DAJade.
 */
final class DAJadeCrop {
    private DAJadeCrop() {}

    static final Identifier CRUX = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaos_crux");
    static final Identifier FEEDER = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaos_feeder");
    static final Identifier PLANTER = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaos_planter");
    private static final String KEY = "da_chaos", PLANTER_KEY = "da_chaos_planter";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(CruxData.INSTANCE, ChaosCruxTile.class);
        r.registerBlockDataProvider(FeederData.INSTANCE, ChaosFeederTile.class);
        r.registerBlockDataProvider(PlanterData.INSTANCE, BlockEntity.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(CruxTip.INSTANCE, ChaosCruxBlock.class);
        r.registerBlockComponent(FeederTip.INSTANCE, ChaosFeederBlock.class);
        r.registerBlockComponent(PlanterTip.INSTANCE, Block.class);
    }

    private static Component side(int dir) {
        return dir < 0 || dir > 5 ? Component.literal("?") : Component.translatable("jade.draconicascension.chaos_crop.side." + Direction.from3DDataValue(dir).getName());
    }

    private static void energy(ITooltip tooltip, CompoundTag t) {
        tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
    }

    private static void starved(ITooltip tooltip) {
        tooltip.add(Component.translatable("jade.draconicascension.chaos_crop.no_power", NumberFormat.shortNum(CropConfig.tuning().opPerTick())).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ crux

    enum CruxData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ChaosCruxTile c)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", c.opStorage.getOPStored());
            t.putLong("m", c.opStorage.getMaxOPStored());
            t.putInt("st", c.status);
            t.putInt("pct", c.percent());
            t.putLong("left", c.ticksToHarvest());
            data.put(KEY, t);
        }

        @Override
        public Identifier getUid() { return CRUX; }
    }

    enum CruxTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            energy(tooltip, t);
            switch (t.getIntOr("st", CropLogic.NO_CROP)) {
                case CropLogic.NO_CROP -> tooltip.add(Component.translatable("jade.draconicascension.chaos_crux.no_crop").withStyle(ChatFormatting.GOLD)); // #119: waiting
                case CropLogic.DISABLED -> tooltip.add(Component.translatable("jade.draconicascension.chaos_crop.disabled").withStyle(ChatFormatting.GRAY));
                case CropLogic.READY -> tooltip.add(Component.translatable("jade.draconicascension.chaos_crop.ready").withStyle(ChatFormatting.GREEN));
                default -> {
                    tooltip.add(Component.translatable("jade.draconicascension.chaos_crop.progress", t.getIntOr("pct", 0),
                            NumberFormat.durationTicks(t.getLongOr("left", 0))).withStyle(ChatFormatting.LIGHT_PURPLE));
                    if (t.getIntOr("st", 0) == CropLogic.STARVED) starved(tooltip);
                }
            }
        }

        @Override
        public Identifier getUid() { return CRUX; }
    }

    // ------------------------------------------------------------------ feeder

    enum FeederData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ChaosFeederTile f)) return;
            long now = accessor.getLevel().getGameTime();
            CompoundTag t = new CompoundTag();
            t.putLong("e", f.opStorage.getOPStored());
            t.putLong("m", f.opStorage.getMaxOPStored());
            Direction d = f.claimedSide();
            t.putInt("side", d == null ? -1 : d.get3DDataValue());
            t.putBoolean("feeding", f.feeding(now));
            t.putBoolean("starved", f.starved(now));
            data.put(KEY, t);
        }

        @Override
        public Identifier getUid() { return FEEDER; }
    }

    enum FeederTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            energy(tooltip, t);
            int side = t.getIntOr("side", -1);
            if (side < 0) tooltip.add(Component.translatable("jade.draconicascension.chaos_feeder.no_planter").withStyle(ChatFormatting.GRAY));
            else tooltip.add(Component.translatable(t.getBooleanOr("feeding", false) ? "jade.draconicascension.chaos_feeder.feeding"
                    : "jade.draconicascension.chaos_feeder.claimed", side(side)).withStyle(ChatFormatting.LIGHT_PURPLE));
            if (t.getBooleanOr("starved", false)) starved(tooltip);
        }

        @Override
        public Identifier getUid() { return FEEDER; }
    }

    // ------------------------------------------------------------------ planter

    enum PlanterData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!ChaosCrop.active()) return;
            BlockEntity be = accessor.getBlockEntity();
            if (!ChaosCrop.isPlanter(be) || !be.hasData(ChaosCrop.PLANTER.get())) return;
            long now = accessor.getLevel().getGameTime();
            PlanterState s = be.getData(ChaosCrop.PLANTER.get());
            if (!s.asking(now)) return;
            CompoundTag t = new CompoundTag();
            t.putInt("pct", s.cycleTicks <= 0 ? 0 : (int) Math.min(100, s.grown * 100 / s.cycleTicks));
            t.putLong("left", Math.max(0, s.cycleTicks - s.grown));
            t.putBoolean("growing", s.growing(now));
            ChaosFeederTile f = ChaosFeederTile.feederOf(accessor.getLevel(), be.getBlockPos());
            int side = -1;
            if (f != null) {
                BlockPos fp = f.getBlockPos(), pp = be.getBlockPos();
                for (Direction d : Direction.values()) if (pp.relative(d).equals(fp)) side = d.get3DDataValue();
            }
            t.putInt("side", side);
            data.put(PLANTER_KEY, t);
        }

        @Override
        public Identifier getUid() { return PLANTER; }
    }

    enum PlanterTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(PLANTER_KEY);
            if (t.isEmpty() || !t.contains("pct")) return;
            tooltip.add(Component.translatable("jade.draconicascension.chaos_crop.progress", t.getIntOr("pct", 0),
                    NumberFormat.durationTicks(t.getLongOr("left", 0))).withStyle(ChatFormatting.LIGHT_PURPLE));
            int side = t.getIntOr("side", -1);
            if (side < 0) tooltip.add(Component.translatable("jade.draconicascension.chaos_planter.no_feeder").withStyle(ChatFormatting.RED));
            else {
                tooltip.add(Component.translatable("jade.draconicascension.chaos_planter.fed_by", side(side)).withStyle(ChatFormatting.GRAY));
                if (!t.getBooleanOr("growing", false)) starved(tooltip);
            }
            // #385: the planter takes no fertilizer while it grows Chaos Seeds; say why.
            tooltip.add(Component.translatable("jade.draconicascension.chaos_planter.no_fertilizer").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return PLANTER; }
    }
}
