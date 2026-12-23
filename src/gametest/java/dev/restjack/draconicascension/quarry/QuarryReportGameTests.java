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
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/** #582: the ore report of a job: live while it runs, then in the Job reports history, saved with the block. */
public final class QuarryReportGameTests {
    private QuarryReportGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_report_job", box, 200, QuarryReportGameTests::job),
                new DAGameTests.Test("quarry_report_history", DAGameTests.AIR_5x4x5, 40, QuarryReportGameTests::history));
    }

    /** Three diamond ores, two iron ores and dirt mined: the report names the ores (most first) and the blocks; kept after a reload. */
    static void job(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIAMOND_ORE);
        for (int i = 0; i < 2; i++) h.setBlock(s.inF(i, 1, 2), Blocks.IRON_ORE);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 4), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(200);
        BlockPos chest = s.controller().offset(0, 0, 2);
        h.setBlock(chest, Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    List<CompoundTag> all = QuarryReport.list(t.reports.get());
                    h.assertValueEqual(all.size(), 1, "one report kept");
                    CompoundTag r = all.getFirst();
                    List<QuarryReport.Line> ores = QuarryReport.ores(r);
                    h.assertValueEqual(ores.size(), 2, "two ore kinds");
                    h.assertValueEqual(ores.get(0), new QuarryReport.Line("minecraft:diamond_ore", 3), "diamonds first");
                    h.assertValueEqual(ores.get(1), new QuarryReport.Line("minecraft:iron_ore", 2), "then iron");
                    h.assertValueEqual(QuarryReport.mined(r), 9L, "blocks mined");
                    h.assertTrue(r.contains("spec"), "the job's setup kept with it");
                    h.assertValueEqual(QuarryReport.ores(t.report.get()).size(), 2, "the Jobs card shows the job just done");
                    h.assertTrue(QuarryJobNotes.reportChat(r) != null, "a chat line for the job's end");
                    CompoundTag saved = t.save.data(false);
                    t.save.load(new CompoundTag(), false);
                    h.assertTrue(QuarryReport.list(t.reports.get()).isEmpty(), "an empty save: no reports");
                    t.save.load(saved, false);
                    h.assertValueEqual(QuarryReport.list(t.reports.get()).size(), 1, "the history is saved");
                    ok(h, t.clear(null), "Cancel job");
                    h.assertTrue(t.report.get().isEmpty(), "Cancel job: no report on the card");
                    h.assertValueEqual(QuarryReport.list(t.reports.get()).size(), 1, "the history stays");
                })
                .thenSucceed();
    }

    /** The history keeps the newest {@link QuarryReport#KEEP}, newest first; a report lists at most KINDS_MAX kinds. */
    static void history(GameTestHelper h) {
        CompoundTag hist = new CompoundTag();
        QuarryReport r = new QuarryReport();
        for (int i = 0; i < QuarryReport.KEEP + 2; i++) {
            r.clear();
            r.ore("minecraft:coal_ore");
            hist = QuarryReport.push(hist, r.save(i + 1), new CompoundTag(), 0);
        }
        List<CompoundTag> all = QuarryReport.list(hist);
        h.assertValueEqual(all.size(), QuarryReport.KEEP, "only the newest kept");
        h.assertValueEqual(QuarryReport.mined(all.getFirst()), (long) QuarryReport.KEEP + 2, "newest first");
        r.clear();
        for (int i = 0; i < QuarryReport.KINDS_MAX + 3; i++) r.ore("minecraft:ore_" + i);
        CompoundTag big = r.save(0);
        h.assertValueEqual(QuarryReport.ores(big).size(), QuarryReport.KINDS_MAX, "kinds named");
        h.assertValueEqual(QuarryReport.more(big), 3L, "the rest counted");
        h.assertValueEqual(QuarryReport.oreTotal(big), (long) QuarryReport.KINDS_MAX + 3, "all counted");
        h.succeed();
    }
}
