package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #519: fixes from the owner's in-game test of the Crystal Quarry. Numbers for a test go on its own block
 * ({@link QuarryTile#testTuning} and the other test fields), never in the shared config.
 */
public final class QuarryFixGameTests {
    private QuarryFixGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_fix_chunk_count", box, 100, QuarryFixGameTests::chunkCount));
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
}
