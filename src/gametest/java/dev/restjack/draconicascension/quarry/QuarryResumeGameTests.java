package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #528 / #525: a stopped, part-dug job after a world reload, and the frame's layer. Numbers go on the test's own block
 * ({@link QuarryTile#testTuning}), never the shared config.
 */
public final class QuarryResumeGameTests {
    private QuarryResumeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_reload_names_chunk", box, 400, QuarryResumeGameTests::reloadNamesChunk),
                new DAGameTests.Test("quarry_frame_layer_goes_down", box, 900, QuarryResumeGameTests::frameLayerGoesDown));
    }

    /**
     * #528 item 3: a job mines a little in F and is stopped; the controller is saved and loaded again (as a world reload
     * does: the chunk the Job page names starts at 0, 0). Still stopped, it names F's chunk again, without mining.
     */
    static void reloadNamesChunk(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(20);
        laneToF(h, t, s, 1);
        BlockPos f = h.absolutePos(s.inF(0, 0, 0));
        int cx = f.getX() >> 4, cz = f.getZ() >> 4;
        long[] minedAtStop = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() > 0, "it mined something"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    h.assertValueEqual(t.chunkX.get(), cx, "running: F's chunk x");
                    h.assertValueEqual(t.chunkZ.get(), cz, "running: F's chunk z");
                    CompoundTag saved = t.data(false);
                    t.chunkX.set(0); // a freshly loaded controller starts at 0, 0
                    t.chunkZ.set(0);
                    t.load(saved, false);
                    minedAtStop[0] = t.mined.get();
                    h.assertTrue(t.jobOn.get() && !t.running.get(), "loaded: the job is kept, stopped");
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(t.chunkX.get(), cx, "loaded and stopped: F's chunk x again");
                    h.assertValueEqual(t.chunkZ.get(), cz, "loaded and stopped: F's chunk z again");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.STOPPED, "still stopped");
                    h.assertValueEqual(t.mined.get(), minedAtStop[0], "nothing mined to find it");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /**
     * #525: the frame tag names the layer the head mines, and it goes down as the job does (sent at most every
     * {@link QuarryFrame#SYNC_GAP} ticks), never under the piece's bottom; the client's pylon feet follow it
     * ({@link QuarryFrame#foot}).
     */
    static void frameLayerGoesDown(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(60);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        int[] first = {QuarryFrame.NO_LAYER};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    first[0] = QuarryTile.frameLayer(t.frame.get());
                    h.assertTrue(first[0] != QuarryFrame.NO_LAYER, "the frame names the layer once the piece starts");
                })
                .thenWaitUntil(() -> {
                    int ly = QuarryTile.frameLayer(t.frame.get());
                    int[] p = QuarryTile.framePiece(t.frame.get());
                    h.assertTrue(p != null, "the piece is named");
                    h.assertTrue(ly == QuarryFrame.NO_LAYER || ly >= p[5], "never under the piece's bottom");
                    h.assertTrue(ly != QuarryFrame.NO_LAYER && ly < first[0], "the layer went down (" + first[0] + " -> " + ly + ")");
                })
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }
}
