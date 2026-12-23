package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.Dismantle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.IntSupplier;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #520 option 8: the comparator mode. A new quarry reads Job progress (0 with no job, even with a full store); in Power
 * store mode a real comparator on a casing (and the controller) follows the store: 0 empty, 8 half, 15 full, and the
 * mode change shows at once. The mode is saved only when it is not the default, and kept by a reload and the wrench.
 * (Job progress itself: {@code quarry_comparator}.)
 */
public final class QuarryComparatorGameTests {
    private QuarryComparatorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_comparator_store_mode", box, 200, QuarryComparatorGameTests::storeMode),
                new DAGameTests.Test("quarry_comparator_mode_kept", box, 100, QuarryComparatorGameTests::modeKept));
    }

    /** Sets the store to {@code op} (no power comes in, and an idle quarry uses none). */
    private static void store(QuarryTile t, long op) {
        t.energy.modifyEnergyStored(op - t.energy.getOPStored());
    }

    static void storeMode(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        BlockPos cmp = QuarryRedstoneGameTests.outside(s);
        Direction toCasing = s.dir() == QuarryMath.EAST ? Direction.EAST : Direction.WEST;
        h.setBlock(cmp, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, toCasing));
        BlockPos ctrlAbs = h.absolutePos(s.controller());
        IntSupplier read = () -> h.getBlockEntity(cmp, ComparatorBlockEntity.class).getOutputSignal();
        IntSupplier onCtrl = () -> h.getBlockState(s.controller()).getAnalogOutputSignal(h.getLevel(), ctrlAbs, Direction.UP);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    h.assertValueEqual((int) t.comparatorMode.get(), QuarryComparator.JOB, "a new quarry: Job progress");
                    store(t, t.energy.getMaxOPStored());
                })
                .thenIdle(QuarryTile.COMPARATOR_TICKS + 2)
                .thenExecute(() -> {
                    h.assertValueEqual(read.getAsInt(), 0, "Job progress, no job, a full store: 0 as before");
                    ok(h, t.setComparatorMode(null, QuarryComparator.STORE), "Power store");
                    h.assertValueEqual(t.comparator(), 15, "the mode change shows at once: full store 15");
                })
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 15, "the comparator: full store 15"))
                .thenExecute(() -> store(t, t.energy.getMaxOPStored() / 2))
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 8, "half full: 8"))
                .thenExecute(() -> {
                    h.assertValueEqual(onCtrl.getAsInt(), 8, "the controller reads the same");
                    store(t, 1);
                })
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 1, "nearly empty: 1"))
                .thenExecute(() -> store(t, 0))
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 0, "empty: 0"))
                .thenExecute(() -> {
                    store(t, t.energy.getMaxOPStored());
                    ok(h, t.setComparatorMode(null, QuarryComparator.JOB), "Job progress again");
                    h.assertValueEqual(t.comparator(), 0, "back to the job at once: no job, 0");
                })
                .thenIdle(QuarryTile.COMPARATOR_TICKS + 2)
                .thenExecute(() -> h.assertValueEqual(read.getAsInt(), 0, "Job progress with a full store: still 0"))
                .thenSucceed();
    }

    static void modeKept(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        h.assertTrue(!t.save.data(true).contains("cmp_mode") && !t.save.data(false).contains("cmp_mode"), "default: nothing saved");
        ok(h, t.setComparatorMode(null, 9), "an unknown mode");
        h.assertValueEqual((int) t.comparatorMode.get(), QuarryComparator.JOB, "an unknown mode is Job progress");
        ok(h, t.setComparatorMode(null, QuarryComparator.STORE), "Power store");
        h.assertValueEqual((int) t.save.data(false).getByteOr("cmp_mode", (byte) 0), QuarryComparator.STORE, "saved");
        QuarryPowerGameTests.reload(h, t);
        h.assertValueEqual((int) t.comparatorMode.get(), QuarryComparator.STORE, "Power store after a reload");
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        BlockState st = level.getBlockState(abs);
        List<ItemStack> drops = Dismantle.asWrench(() -> {
            List<ItemStack> d = Block.getDrops(st, level, abs, level.getBlockEntity(abs));
            level.removeBlock(abs, false);
            return d;
        });
        h.assertValueEqual(drops.size(), 1, "the controller");
        h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        QuarryTile back = h.getBlockEntity(s.controller(), QuarryTile.class);
        back.applyComponentsFromItemStack(drops.getFirst());
        h.assertValueEqual((int) back.comparatorMode.get(), QuarryComparator.STORE, "Power store kept by the wrench");
        ok(h, back.setComparatorMode(null, QuarryComparator.JOB), "Job progress");
        h.assertTrue(!back.save.data(false).contains("cmp_mode"), "back to the default: nothing saved");
        h.succeed();
    }
}
