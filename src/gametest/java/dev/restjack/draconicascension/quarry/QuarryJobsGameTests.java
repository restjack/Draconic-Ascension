package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.*;

/**
 * #534, the Jobs tab on the server: a queued job loaded into Setup, changed and saved in its place (with no job, and
 * with a job set, when Setup shows that job again after); Start on the Jobs tab runs the first queued job; the finished
 * job's summary (chunks, blocks, time, OP) and its map stay after the job ends and over a save, until Cancel job.
 */
public final class QuarryJobsGameTests {
    private QuarryJobsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_jobs_edit_queued", box, 60, QuarryJobsGameTests::editQueued),
                new DAGameTests.Test("quarry_jobs_done_summary", box, 300, QuarryJobsGameTests::doneSummary));
    }

    /** Two lanes queued; job 2 is loaded, turned east and saved; then edited again while a job is set. */
    static void editQueued(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.settings(null, QuarryMath.NORTH, 2, false, QuarryMath.FLOOR_BEDROCK), "lane north");
                    ok(h, t.queueAdd(null), "job 1");
                    ok(h, t.settings(null, QuarryMath.SOUTH, 3, false, QuarryMath.FLOOR_BEDROCK), "lane south");
                    ok(h, t.queueAdd(null), "job 2");
                    ok(h, t.settings(null, QuarryMath.WEST, 1, false, QuarryMath.FLOOR_BEDROCK), "the draft: west");
                    ok(h, t.queueEdit(null, 1), "job 2 onto Setup");
                    h.assertValueEqual(t.queueEdit.get(), 1, "editing job 2");
                    h.assertValueEqual(t.setup().dir(), QuarryMath.SOUTH, "Setup shows job 2");
                    h.assertValueEqual(t.start(null), "queue_edit.start", "no Start while a queued job is on Setup");
                    ok(h, t.settings(null, QuarryMath.EAST, 4, false, QuarryMath.FLOOR_BEDROCK), "job 2 turned east");
                    ok(h, t.queueAdd(null), "Save");
                    h.assertValueEqual(t.queued().size(), 2, "saved in its place, not added");
                    h.assertValueEqual(t.queued().get(1).dir(), QuarryMath.EAST, "job 2 is east now");
                    h.assertValueEqual(t.queued().get(1).length(), 4, "and 4 long");
                    h.assertValueEqual(t.queued().get(0).dir(), QuarryMath.NORTH, "job 1 untouched");
                    h.assertValueEqual(t.queueEdit.get(), -1, "editing over");
                    h.assertValueEqual(t.setup().dir(), QuarryMath.WEST, "Setup shows the draft again");
                    // the same job twice: editing stops, nothing changes
                    ok(h, t.queueEdit(null, 0), "job 1 onto Setup");
                    ok(h, t.queueEdit(null, 0), "job 1 again: stop editing");
                    h.assertValueEqual(t.queueEdit.get(), -1, "not editing");
                    h.assertValueEqual(t.setup().dir(), QuarryMath.WEST, "the draft back");
                    // with a job set: Setup is locked, except for the queued job being edited
                    ok(h, t.start(null), "the draft starts");
                    ok(h, t.stop(null), "and stops (the job stays set)");
                    h.assertValueEqual(t.settings(null, QuarryMath.NORTH, 1, false, QuarryMath.FLOOR_BEDROCK), "job_set", "Setup locked");
                    ok(h, t.queueEdit(null, 0), "job 1 onto Setup while a job is set");
                    ok(h, t.settings(null, QuarryMath.SOUTH, 2, false, QuarryMath.FLOOR_BEDROCK), "job 1 may change");
                    ok(h, t.queueAdd(null), "Save");
                    h.assertValueEqual(t.queued().get(0).dir(), QuarryMath.SOUTH, "job 1 is south now");
                    h.assertValueEqual(t.setup().dir(), QuarryMath.WEST, "Setup shows the set job again");
                    // moving the queue ends an edit
                    ok(h, t.queueEdit(null, 1), "job 2 onto Setup");
                    ok(h, t.queueMove(null, 1, -1), "job 2 moved up");
                    h.assertValueEqual(t.queueEdit.get(), -1, "the edit ended");
                })
                .thenSucceed();
    }

    /**
     * A 4 x 4 box of dirt in F queued, started from the Jobs tab's Start (no job set): it runs, and when it ends the
     * summary says 1 chunk, 16 blocks, the time worked and the OP used, and the map stays all done. A save and load keeps
     * both; Cancel job clears them.
     */
    static void doneSummary(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 1, Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(400);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        long[] before = new long[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    boxInF(h, t, s, 0, 1, 0, 3, 1, 3);
                    ok(h, t.queueAdd(null), "the box queued");
                    ok(h, t.settings(null, QuarryMath.NORTH, 1, false, QuarryMath.FLOOR_BEDROCK), "Setup: something else");
                    before[0] = t.energy.getOPStored();
                    ok(h, t.startQueued(null), "the Jobs tab's Start");
                    h.assertTrue(t.queued().isEmpty(), "the queued box started, not the setup");
                    h.assertValueEqual(t.job().mode(), QuarryMath.BOX, "a box job");
                    h.assertTrue(!t.jobSpec.get().isEmpty(), "the card has the job's name");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    CompoundTag d = t.done.get();
                    h.assertValueEqual(d.getIntOr("chunks", 0), 1, "one chunk");
                    h.assertValueEqual(d.getLongOr("blocks", 0L), 16L, "16 blocks mined");
                    h.assertTrue(d.getLongOr("ticks", 0L) > 0, "time worked counted");
                    h.assertValueEqual(d.getLongOr("op", 0L), before[0] - t.energy.getOPStored(), "the OP it used");
                    h.assertTrue(d.getLongOr("op", 0L) >= 16 * QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 0), "at least 16 blocks' worth");
                    h.assertValueEqual(QuarrySpecs.load(d.getCompoundOrEmpty("spec")).mode(), QuarryMath.BOX, "the job's setup kept");
                    h.assertTrue(t.jobSpec.get().isEmpty(), "no job set now");
                    allDone(h, t, "after the end");
                    CompoundTag saved = t.data(false);
                    t.load(saved, false);
                    h.assertValueEqual(t.done.get().getLongOr("blocks", 0L), 16L, "the summary over a save");
                    allDone(h, t, "after a load");
                    ok(h, t.clear(null), "Cancel job");
                    h.assertTrue(t.done.get().isEmpty(), "summary cleared");
                    h.assertTrue(t.map.get().isEmpty(), "map cleared");
                })
                .thenSucceed();
    }

    private static void allDone(GameTestHelper h, QuarryTile t, String when) {
        int[][] m = QuarryTile.mapOf(t.map.get());
        h.assertTrue(m.length == 1, "one piece on the map " + when + ": " + m.length);
        h.assertValueEqual(m[0][2], (int) QuarryTile.MAP_DONE, "done " + when);
        h.assertValueEqual(m[0][4], 16, "16 mined in it " + when);
    }
}
