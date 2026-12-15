package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.quarry;

/**
 * #519: fixes from the owner's in-game test of the Crystal Quarry. Numbers for a test go on its own block
 * ({@link QuarryTile#testTuning} and the other test fields), never in the shared config.
 */
public final class QuarryFixGameTests {
    private QuarryFixGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_fix_chunk_count", box, 100, QuarryFixGameTests::chunkCount),
                new DAGameTests.Test("quarry_fix_power_meter", box, 300, QuarryFixGameTests::powerMeter));
    }

    /**
     * Item 3: a 16 x 16 x 16 box off the chunk grid touches 4 chunks. The Setup estimate, the cap and the job's count
     * agree on 4 (it was "1 of 144" on Setup and "4/4" on the Job page); with a cap of 3 it is refused, saying 4.
     */
    static void chunkCount(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    BlockPos c = h.absolutePos(s.controller());
                    // north-west corner 8 blocks into a chunk on both axes, so it crosses two chunk lines
                    int x0 = ((c.getX() >> 4) << 4) + 8 - c.getX(), z0 = ((c.getZ() >> 4) << 4) - 24 - c.getZ();
                    ok(h, t.setup(null, t.setup().withMode(QuarryMath.BOX).withBox(QuarryMath.SIDE_MARKED, x0, 4, z0, 16, 16, 16)), "box set");
                    QuarryMath.Plan p = t.planOf(t.setup());
                    h.assertValueEqual(p.chunks(), 4, "the estimate counts the 4 chunks it touches");
                    h.assertValueEqual(p.total(), 4, "4 pieces");
                    t.testTuning = fast(1).withCap(3);
                    h.assertValueEqual(t.start(null), "too_big", "over a cap of 3");
                    t.testTuning = fast(1);
                    ok(h, t.start(null), "Start");
                    h.assertValueEqual(t.total.get(), 4, "the Job page's count: 4");
                    ok(h, t.stop(null), "Stop");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /**
     * Item 1: a Drake quarry's store really fills and drains, in the numbers its screen reads (the store's stored,
     * capacity and I/O, synced with it, and {@link QuarryTile#drawNow}). Empty, then 20,000 OP a tick into a casing for
     * 10 ticks: 200,000 stored and the input shows. Mining dirt: the store goes down by the blocks' cost and the draw
     * shows; with the job stopped the draw falls back to 0.
     */
    static void powerMeter(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 4);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        BlockPos casing = h.absolutePos(s.backCasing());
        h.startSequence()
                .thenIdle(25) // emptying it counted as a draw: the tracker's second goes by
                .thenExecute(() -> {
                    h.assertValueEqual(t.energy.getOPStored(), 0L, "empty");
                    h.assertValueEqual(t.drawNow(), 0L, "no draw");
                    h.assertValueEqual(t.energy.getMaxOPStored(), QuarryMath.buffer(t.testTuning, QuarryMath.DRAKE), "the bar's capacity is the tier's store");
                    h.assertTrue(QuarryMath.input(t.testTuning, QuarryMath.DRAKE) == 20_000L, "Drake takes 20,000 OP a tick");
                })
                .thenExecuteFor(10, () -> {
                    var op = h.getLevel().getCapability(CapabilityOP.OP, casing, Direction.UP);
                    h.assertTrue(op != null, "power goes in through a casing");
                    h.assertValueEqual(op.receiveOP(1_000_000, false), 20_000L, "20,000 OP a tick");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.energy.getOPStored(), 200_000L, "it filled");
                    h.assertTrue(t.inputNow() > 0, "the I/O shows the power coming in: " + t.inputNow());
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 8, "mining"))
                .thenExecute(() -> {
                    long mined = t.mined.get();
                    h.assertValueEqual(t.energy.getOPStored(), 200_000L - mined * each, "it drained by the blocks mined");
                    h.assertTrue(t.drawNow() > 0, "the draw shows: " + t.drawNow());
                    ok(h, t.stop(null), "Stop");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.drawNow(), 0L, "no draw once stopped"))
                .thenSucceed();
    }
}
