package dev.restjack.draconicascension.quarry;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;
import java.util.Arrays;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;
import static dev.restjack.draconicascension.quarry.QuarryMath.Plan;
import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * A Crystal Quarry's liquids (#638: moved out of {@link QuarryTile}): the pass that makes the liquid in a layer solid
 * before it is mined (#516), Liquid Void into a fluid store or a Rift Tank, and Lava to Power.
 */
final class QuarryLiquids {
    private final QuarryTile tile;

    QuarryLiquids(QuarryTile tile) {
        this.tile = tile;
    }

    /** Lava to Power: a lava source pumped away for {@code lavaOP} OP (what the store has room for). */
    void pumpLava(ServerLevel sl, BlockPos p) {
        long room = Math.max(0, tile.energy.getMaxOPStored() - tile.energy.getOPStored());
        long gain = Math.min(room, Math.max(0, tile.effects().lavaOP()));
        if (gain > 0) tile.energy.modifyEnergyStored(gain);
        tile.testLava++;
        sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** #516: the job's outline ({@link Plan#bounds}), kept while the plan stays the same. */
    int[] areaBox(Plan pl) {
        if (boxOf != pl || box == null) {
            box = pl.bounds();
            boxOf = pl;
        }
        return box;
    }

    private @Nullable Plan boxOf;

    private int @Nullable [] box;

    /** #516: a piece and a layer in one number, for {@link QuarryTile#liquidDone}. */
    static long layerKey(int piece, int y) {
        return (long) piece << 32 | (y & 0xFFFFFFFFL);
    }

    /**
     * #516: what happens to the liquid at {@code pos} ({@link QuarryMath#liquidStep}). On the area's edge with liquid just
     * outside it is always made solid and kept as the wall.
     */
    QuarryMath.LiquidStep liquidStep(ServerLevel sl, BlockPos pos, BlockState bs, QuarryModules.Active m, int[] box) {
        QuarryMath.Liquid l = QuarryWorld.liquid(bs);
        if (l == QuarryMath.Liquid.NONE || l == QuarryMath.Liquid.OTHER) return QuarryMath.LiquidStep.NONE;
        boolean wall = QuarryWorld.sealFor(sl, pos, box) != null;
        return QuarryMath.liquidStep(l, m.has(QuarryModules.Kind.LAVA_POWER), m.liquidVoid(), wall);
    }

    /**
     * #516: the liquid pass of layer {@code y} of a piece, and of the layer above it while that is inside the piece:
     * every water and lava block there is made solid, or pumped away by Lava to Power or Liquid Void, before a block of
     * the layer is mined, so nothing flows into the pit. Liquid outside the area is never touched. Each block costs one
     * block's time, and power as a block (Lava to Power, Liquid Void) or {@code solid} OP (made solid). Returns null when
     * the pass is done, RUNNING when the head's time ran out (it goes on next tick; what is done stays done), or the
     * state it waits in. Sections with no fluid at all are passed over at once.
     */
    @Nullable State liquidPass(ServerLevel sl, Part part, int y, int h, QuarryModules.Active m, int[] box, long cost,
                                       long solid, FakePlayer as) {
        LevelChunk ch = sl.getChunk(part.cx(), part.cz());
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int ly = y + 1; ly >= y; ly--) {
            if (ly > part.top() || ly > sl.getMaxY() || ly < sl.getMinY()) continue;
            int si = sl.getSectionIndex(ly);
            if (si < 0 || si >= ch.getSections().length) continue;
            var sec = ch.getSections()[si];
            if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(b -> !b.getFluidState().isEmpty())) continue;
            for (int z = part.z0(); z <= part.z1(); z++)
                for (int x = part.x0(); x <= part.x1(); x++) {
                    BlockState bs = sec.getBlockState(x & 15, ly & 15, z & 15);
                    if (bs.getFluidState().isEmpty()) continue;
                    q.set(x, ly, z);
                    if (tile.ownBlock(q)) continue;
                    QuarryMath.LiquidStep step = liquidStep(sl, q, bs, m, box);
                    if (step == QuarryMath.LiquidStep.NONE) continue;
                    if (tile.budgets[h] < 20) return State.RUNNING;
                    if (sl.getServer().isUnderSpawnProtection(sl, q, as)) continue; // the head waits there when it gets to it
                    if (QuarryWorld.cancelled(sl, q, bs, as)) return State.PROTECTED; // #632: a claim mod's water stays as it is
                    State w = solidify(sl, q.immutable(), bs, step, m, cost, solid);
                    if (w != null) return w;
                    tile.budgets[h] -= 20;
                }
        }
        return null;
    }

    /**
     * #516: one liquid block's step: pumped (Lava to Power), to the tank or cleared (Liquid Void), or made solid (a
     * waterlogged block drained, its water to the tank with Liquid Void). Null when done, NO_POWER when the store
     * can't pay for it.
     */
    @Nullable State solidify(ServerLevel sl, BlockPos p, BlockState bs, QuarryMath.LiquidStep step, QuarryModules.Active m, long cost, long solid) {
        boolean asBlock = step == QuarryMath.LiquidStep.POWER || step == QuarryMath.LiquidStep.VOID
                || step == QuarryMath.LiquidStep.DRAIN && m.liquidVoid();
        long price = asBlock ? cost : solid;
        if (price > 0 && tile.energy.getOPStored() < price) {
            Arrays.fill(tile.budgets, 0);
            return State.NO_POWER;
        }
        switch (step) {
            case POWER -> pumpLava(sl, p);
            case VOID -> clearLiquid(sl, p, bs);
            case DRAIN -> {
                if (m.liquidVoid()) tile.tank.toTank(sl, bs.getFluidState());
                BlockState to = QuarryWorld.solidOf(step, bs);
                sl.setBlock(p, to, Block.UPDATE_ALL);
                if (QuarryWorld.sealBlock(to)) tile.made.add(p.asLong()); // #519
                tile.testDrained++;
            }
            default -> {
                BlockState to = QuarryWorld.solidOf(step, bs);
                if (to == null) return null;
                sl.setBlock(p, to, Block.UPDATE_ALL);
                if (QuarryWorld.sealBlock(to)) tile.made.add(p.asLong()); // #519
                tile.testSolid++;
            }
        }
        if (price > 0) tile.energy.modifyEnergyStored(-price);
        tile.setChanged();
        return null;
    }

    /** Part 4a Liquid Void: a source goes into the first fluid store touching a casing that takes a whole bucket (a Rift Tank); then the block is cleared. */
    void clearLiquid(ServerLevel sl, BlockPos p, BlockState bs) {
        tile.testVoided++;
        tile.tally.liquid(); // #582
        tile.tallyDirty = true;
        tile.tank.toTank(sl, bs.getFluidState());
        sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * #576 Rift Output: the Rift Tank channel the module was linked to, when it is on, the channel is there, the owner
     * may still send to it (the channel's scope, as for pipes) and a one-dimension channel is this quarry's dimension;
     * null otherwise.
     */
    dev.restjack.draconicascension.tank.TankChannels.@Nullable Channel riftTank(ServerLevel sl) {
        if (!tile.activeModules().has(QuarryModules.Kind.RIFT_OUTPUT)) return null;
        CompoundTag r = tile.riftLink();
        String key = r == null ? "" : r.getStringOr("tank", "");
        if (key.isEmpty()) return null;
        int at = key.indexOf('@');
        if (at >= 0 && !key.substring(at + 1).equals(sl.dimension().identifier().toString())) return null;
        var ch = dev.restjack.draconicascension.tank.TankChannels.get(sl.getServer()).find(key);
        if (ch == null) return null;
        var k = dev.restjack.draconicascension.vault.VaultKey.parse(at < 0 ? key : key.substring(0, at));
        return k != null && dev.restjack.draconicascension.vault.VaultNetwork.ownerMayUse(sl.getServer(), tile.owner.get(), k) ? ch : null;
    }
}
