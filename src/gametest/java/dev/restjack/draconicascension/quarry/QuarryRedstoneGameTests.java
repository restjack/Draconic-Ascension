package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #515: the Crystal Quarry's redstone Control and comparator. Every mode (Always on, With signal, Without signal, Always
 * off) with and without a signal; a signal on a casing or under the controller counts; a redstone pause keeps the job,
 * lets the mined chunk go and carries on where it stopped (nothing mined twice); a comparator on a casing reads 0 with
 * no job, 1 to 14 while it runs and 15 when it is done (the controller the same).
 */
public final class QuarryRedstoneGameTests {
    private QuarryRedstoneGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_redstone_modes", box, 300, QuarryRedstoneGameTests::modes),
                new DAGameTests.Test("quarry_redstone_signal_sources", box, 60, QuarryRedstoneGameTests::sources),
                new DAGameTests.Test("quarry_redstone_pause_keeps_job", box, 400, QuarryRedstoneGameTests::pauseKeepsJob),
                new DAGameTests.Test("quarry_comparator", box, 400, QuarryRedstoneGameTests::comparator));
    }

    /** The spot just outside the back casing (away from F), where a redstone block or a comparator touches it. */
    static BlockPos outside(Site s) {
        return s.backCasing().offset(s.dir() == QuarryMath.EAST ? -1 : 1, 0, 0);
    }

    /** A slow job on F (eight blocks of dirt, one block a second): it keeps running through a test. */
    static QuarryTile slowJob(GameTestHelper h, Site s, boolean loading) {
        QuarryGameTests.floor(h);
        for (int i = 0; i < 8; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1).withLoading(loading, false);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        return t;
    }

    static GameTestSequence expect(GameTestSequence q, GameTestHelper h, QuarryTile t, boolean runs, String what) {
        return q.thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), runs ? QuarryMath.State.RUNNING : QuarryMath.State.REDSTONE, what));
    }

    /** Each mode, stepped like the screen's tab, with a redstone block on the back casing and without. */
    static void modes(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = slowJob(h, s, false);
        BlockPos sig = outside(s);
        RedstoneControl rc = RedstoneControl.STANDARD;
        GameTestSequence q = h.startSequence().thenIdle(2).thenExecute(() -> ok(h, t.start(null), "Start"));
        q = expect(q, h, t, true, "Always on, no signal: runs");
        q = q.thenExecute(() -> h.setBlock(sig, Blocks.REDSTONE_BLOCK));
        q = expect(q, h, t, true, "Always on, a signal: runs");
        q = q.thenExecute(() -> {
            ok(h, t.stepRedstone(null, 1), "a step");
            h.assertValueEqual(rc.mode(t.redstone.get()), RedstoneControl.Mode.WITH_SIGNAL, "the next mode");
        });
        q = expect(q, h, t, true, "With signal, a signal: runs");
        q = q.thenExecute(() -> h.setBlock(sig, Blocks.AIR));
        q = expect(q, h, t, false, "With signal, no signal: paused by redstone");
        q = q.thenExecute(() -> {
            ok(h, t.stepRedstone(null, 1), "a step");
            h.assertValueEqual(rc.mode(t.redstone.get()), RedstoneControl.Mode.WITHOUT_SIGNAL, "the next mode");
        });
        q = expect(q, h, t, true, "Without signal, no signal: runs");
        q = q.thenExecute(() -> h.setBlock(sig, Blocks.REDSTONE_BLOCK));
        q = expect(q, h, t, false, "Without signal, a signal: paused");
        q = q.thenExecute(() -> {
            ok(h, t.stepRedstone(null, 1), "a step");
            h.assertValueEqual(rc.mode(t.redstone.get()), RedstoneControl.Mode.ALWAYS_OFF, "the next mode");
        });
        q = expect(q, h, t, false, "Always off, a signal: paused");
        q = q.thenExecute(() -> h.setBlock(sig, Blocks.AIR));
        q = expect(q, h, t, false, "Always off, no signal: paused");
        q = q.thenExecute(() -> {
            ok(h, t.stepRedstone(null, 1), "a step");
            h.assertValueEqual(rc.mode(t.redstone.get()), RedstoneControl.Mode.ALWAYS_ON, "round to Always on");
        });
        expect(q, h, t, true, "Always on again: runs").thenSucceed();
    }

    /** A signal on the back casing, or under the controller, is read; none when it goes. Read only on a change. */
    static void sources(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = slowJob(h, s, false);
        BlockPos sig = outside(s), under = s.controller().below();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    h.assertValueEqual((int) t.signal.get(), 0, "no signal");
                    h.setBlock(sig, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> h.assertValueEqual((int) t.signal.get(), 15, "a redstone block on a casing"))
                .thenExecute(() -> h.setBlock(sig, Blocks.AIR))
                .thenWaitUntil(() -> h.assertValueEqual((int) t.signal.get(), 0, "gone"))
                .thenExecute(() -> h.setBlock(under, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertValueEqual((int) t.signal.get(), 15, "a redstone block under the controller"))
                .thenExecute(() -> h.setBlock(under, Blocks.STONE))
                .thenWaitUntil(() -> h.assertValueEqual((int) t.signal.get(), 0, "gone again"))
                .thenSucceed();
    }

    /**
     * With signal: it mines with a signal. The signal goes: paused by redstone, the job kept, nothing mined while paused,
     * and only its own chunk held (F let go). The signal back: it carries on and finishes with each block mined once.
     */
    static void pauseKeepsJob(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = slowJob(h, s, true);
        t.testLog = new java.util.ArrayList<>();
        BlockPos sig = outside(s);
        long[] at = new long[1];
        h.startSequence()
                .thenExecute(() -> {
                    h.setBlock(sig, Blocks.REDSTONE_BLOCK);
                    t.stepRedstone(null, 1); // With signal
                })
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 2, "mining with the signal"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 2, "running: its own chunk and F");
                    h.setBlock(sig, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.REDSTONE, "paused by redstone"))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertTrue(t.jobOn.get() && t.running.get(), "the job is kept");
                    h.assertValueEqual(t.heldChunks(), 1, "paused: its own chunk only, F let go");
                    at[0] = t.mined.get();
                })
                .thenIdle(50)
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), at[0], "nothing mined while paused");
                    h.setBlock(sig, Blocks.REDSTONE_BLOCK);
                    t.testTuning = fast(40).withLoading(true, false);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "carries on and finishes"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 8L, "all eight mined");
                    h.assertValueEqual(t.testLog.size(), (int) new java.util.HashSet<>(t.testLog).size(), "no block mined twice");
                })
                .thenSucceed();
    }

    /** A real comparator on the back casing, and the controller's own reading: 0 no job, 1-14 running, 15 done. */
    static void comparator(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = slowJob(h, s, false);
        BlockPos cmp = outside(s);
        Direction toCasing = s.dir() == QuarryMath.EAST ? Direction.EAST : Direction.WEST;
        h.setBlock(cmp, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, toCasing));
        BlockPos casingAbs = h.absolutePos(s.backCasing()), ctrlAbs = h.absolutePos(s.controller());
        java.util.function.IntSupplier read = () -> h.getBlockEntity(cmp, ComparatorBlockEntity.class).getOutputSignal();
        java.util.function.IntSupplier onCasing = () -> h.getBlockState(s.backCasing()).getAnalogOutputSignal(h.getLevel(), casingAbs, toCasing.getOpposite());
        java.util.function.IntSupplier onCtrl = () -> h.getBlockState(s.controller()).getAnalogOutputSignal(h.getLevel(), ctrlAbs, Direction.UP);
        h.startSequence()
                .thenIdle(QuarryTile.COMPARATOR_TICKS + 2)
                .thenExecute(() -> {
                    h.assertValueEqual(onCasing.getAsInt(), 0, "no job: 0 on the casing");
                    h.assertValueEqual(onCtrl.getAsInt(), 0, "no job: 0 on the controller");
                    h.assertValueEqual(read.getAsInt(), 0, "no job: the comparator gives 0");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertTrue(read.getAsInt() >= 1 && read.getAsInt() <= 14, "running: the comparator gives 1 to 14, was " + read.getAsInt()))
                .thenExecute(() -> {
                    h.assertValueEqual(onCtrl.getAsInt(), onCasing.getAsInt(), "the controller reads the same as a casing");
                    t.testTuning = fast(4000);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "finished"))
                .thenWaitUntil(() -> h.assertValueEqual(read.getAsInt(), 15, "done: the comparator gives 15"))
                .thenExecute(() -> h.assertValueEqual(onCtrl.getAsInt(), 15, "done: 15 on the controller"))
                .thenSucceed();
    }
}
