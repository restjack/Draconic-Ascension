package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #594: Restore only on a pit the quarry did not dig. The owner's case: a Box dig over a pit that was already there
 * saved the pit's floor as its ground, so Restore after it put back nothing. Now saved ground counts only for columns
 * where it lies above the ground now, column by column, else the seed copy, else level ground; and only when it was
 * saved in this dimension by this controller where it stands. The estimate and the fill use the same ground, and a fill
 * short of blocks fills what it has and waits.
 */
public final class QuarryRestorePitGameTests {
    private QuarryRestorePitGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(new DAGameTests.Test("quarry_restore_dug_pit", box, 900, QuarryRestorePitGameTests::dugPit),
                new DAGameTests.Test("quarry_restore_partial_saved", box, 400, QuarryRestorePitGameTests::partialSaved),
                new DAGameTests.Test("quarry_restore_foreign_saved", box, 100, QuarryRestorePitGameTests::foreignSaved),
                new DAGameTests.Test("quarry_restore_short_waits", box, 600, QuarryRestorePitGameTests::shortWaits));
    }

    /** The undug land round F (not under the quarry): stone up to {@code top - 1}, grass at {@code top}. */
    static void ring(GameTestHelper h, Site s, int top) {
        BlockPos c = s.controller();
        for (int x = -1; x <= 16; x++)
            for (int z = -1; z <= 16; z++) {
                if (x >= 0 && x < 16 && z >= 0 && z < 16) continue;
                BlockPos col = s.inF(x, 0, z);
                if (Math.abs(col.getX() - c.getX()) <= 1 && Math.abs(col.getZ() - c.getZ()) <= 1) continue; // the quarry
                for (int y = 1; y < top; y++) h.setBlock(s.inF(x, y, z), Blocks.STONE);
                h.setBlock(s.inF(x, top, z), Blocks.GRASS_BLOCK);
            }
    }

    /** A seed whose land is stone with grass at y 5 (relative); a pit's own check can't tell (UNSURE), the ring can. */
    static SeedTerrain.Source pitSeed(GameTestHelper h, Site s) {
        int y0 = h.absolutePos(s.inF(0, 0, 0)).getY();
        var copy = new SeedTerrain.Copy() {
            @Override
            public BlockState at(int x, int y, int z) {
                int ry = y - y0;
                return ry > 5 ? Blocks.AIR.defaultBlockState() : ry == 5 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return y0 + 5;
            }
        };
        return new SeedTerrain.Source() {
            @Override
            public boolean supported() {
                return true;
            }

            @Override
            public SeedTerrain.Copy copy(int cx, int cz) {
                return copy;
            }

            @Override
            public boolean failed(int cx, int cz) {
                return false;
            }

            @Override
            public LaserRestore.Verdict verdict(ServerLevel level, int cx, int cz) {
                return LaserRestore.Verdict.UNSURE;
            }
        };
    }

    /** Saved ground for F (the Setup lane's one piece): grass at y {@code y} (relative) where {@code where} says. */
    static QuarryRestore.Records saved(GameTestHelper h, Site s, int y, java.util.function.BiPredicate<Integer, Integer> where) {
        int minY = h.getLevel().getMinY(), ay = h.absolutePos(s.inF(0, y, 0)).getY();
        int[] cols = new int[256];
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                if (!where.test(x, z)) continue;
                BlockPos a = h.absolutePos(s.inF(x, y, z));
                cols[QuarryRestore.index(a.getX(), a.getZ())] = QuarryRestore.pack(ay, minY, 0); // palette 0: grass
            }
        QuarryRestore.Records r = new QuarryRestore.Records();
        r.put(0, cols);
        return r;
    }

    static String dim(GameTestHelper h) {
        return h.getLevel().dimension().identifier().toString();
    }

    /**
     * The owner's case: F is a pit nobody here dug. A Box (here the lane over F) is dug over it with Restore off: it
     * saves the pit's floor as its ground. Restore then fills F from the world seed (the ring agrees), not to the
     * floor: every column, as many blocks as the estimate said.
     */
    static void dugPit(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        ring(h, s, 5);
        QuarryTile t = QuarryFixGameTests.fillOnly(h, s, pitSeed(h, s));
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore off for the dig");
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start the dig over the pit"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the dig"))
                .thenExecute(() -> {
                    h.assertTrue(t.hasLast.get(), "the dig saved its ground (the pit's floor)");
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
                    QuarryFixGameTests.press(h, t);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
                            h.assertFalse(h.getBlockState(s.inF(x, 1, z)).isAir(), "filled at the bottom");
                        }
                    int[] from = t.testOnlyFrom;
                    h.assertTrue(from != null, "the log line's counts");
                    h.assertValueEqual(from[0], 0, "no column from the saved pit floor");
                    h.assertValueEqual(from[1], 256, "every column from the world seed");
                    h.assertValueEqual(t.restored(), 16L * 16 * 5, "all of the pit put back");
                })
                .thenSucceed();
    }

    /**
     * Half of F has saved ground (grass at y 5), the other half none: the saved half fills to it, the other half to
     * level ground (y 3, like the land round it), not left empty. The estimate's count is what the fill puts back.
     */
    static void partialSaved(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        ring(h, s, 3);
        QuarryTile t = QuarryFixGameTests.fillOnly(h, s, QuarryRestore.NO_SEED);
        long[] est = new long[1];
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    t.testSetLast(t.setup(), saved(h, s, 5, (x, z) -> x < 8), dim(h), t.getBlockPos().asLong());
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost first");
                    QuarryFill.Estimate e = t.fillAskNow();
                    h.assertValueEqual(e.from()[0], 128, "128 columns saved");
                    h.assertValueEqual(e.from()[2], 128, "128 columns level");
                    est[0] = e.blocks();
                    ok(h, t.fillArea(null), "the second press starts it");
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            int top = x < 8 ? 5 : 3;
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, top, z));
                            if (top < 5) h.assertBlockPresent(Blocks.AIR, s.inF(x, top + 1, z)); // y 6 is the test box's roof
                        }
                    h.assertValueEqual(t.testOnlyFrom[0], 128, "saved columns");
                    h.assertValueEqual(t.testOnlyFrom[2], 128, "level columns");
                    h.assertValueEqual(t.restored(), est[0], "the fill puts back what the estimate said");
                    h.assertValueEqual(est[0], 128L * 5 + 128L * 3, "the estimate");
                })
                .thenSucceed();
    }

    /** Saved ground from another dimension, or saved by a controller at another spot, is left out: level ground instead. */
    static void foreignSaved(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        ring(h, s, 3);
        QuarryTile t = QuarryFixGameTests.fillOnly(h, s, QuarryRestore.NO_SEED);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    var all = saved(h, s, 5, (x, z) -> true);
                    long here = t.getBlockPos().asLong();
                    t.testSetLast(t.setup(), all, dim(h), here);
                    QuarryFill.Estimate e = t.fillEstimate(h.getLevel(), t.planOf(t.setup()), false);
                    h.assertValueEqual(e.from()[0], 256, "saved here: used");
                    t.testSetLast(t.setup(), all, "minecraft:the_nether", here);
                    e = t.fillEstimate(h.getLevel(), t.planOf(t.setup()), false);
                    h.assertValueEqual(e.from()[0], 0, "saved in another dimension: left out");
                    h.assertValueEqual(e.from()[2], 256, "level ground instead");
                    t.testSetLast(t.setup(), all, dim(h), t.getBlockPos().offset(64, 0, 0).asLong());
                    e = t.fillEstimate(h.getLevel(), t.planOf(t.setup()), false);
                    h.assertValueEqual(e.from()[0], 0, "saved by a controller somewhere else: left out");
                    h.assertValueEqual(e.from()[2], 256, "level ground instead");
                })
                .thenSucceed();
    }

    /**
     * Short of blocks: a Wyvern quarry with 64 stone fills the pit to level ground with what it has and then waits for
     * more (not Done with nothing put back).
     */
    static void shortWaits(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        ring(h, s, 3);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = QuarryRestoreGameTests.ready(h, s, chest, QuarryRestore.NO_SEED);
        QuarryRestoreTabGameTests.fillChest(h, chest, net.minecraft.world.item.Items.STONE, 64);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    QuarryFixGameTests.both(h, t, chest);
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost first");
                    h.assertTrue(t.fillAskNow().missing() > 0, "blocks missing: " + t.fillAskNow());
                    ok(h, t.fillArea(null), "the second press starts it");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "it waits for blocks"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 64L, "the 64 stone it had are put down");
                    h.assertTrue(t.jobOn.get(), "the fill is still on, not Done");
                })
                .thenSucceed();
    }
}
