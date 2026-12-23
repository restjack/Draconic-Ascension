package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #593: the restore pass after a dig and a Restore only job with three heads: each head fills its own piece at one
 * head's speed (all three show the teal swarm), so the total is the speed the quarry digs, as when one head filled at
 * all three heads' speed. The area: a Setup box 8 wide (4 columns of the controller's chunk, 4 of F) and 2 long (z 15
 * and 16), so it touches 4 chunks (4 pieces of 4 columns); saved ground puts grass at y 5 in 3 of them, the 4th (the
 * controller's chunk at z 16) has none and its level ground is the floor, so 3 pieces of 20 blocks are filled.
 * Numbers go on the test's own block, never the shared config.
 */
public final class QuarryRestoreHeadsGameTests {
    private QuarryRestoreHeadsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_restore_heads_own_pieces", box, 400, QuarryRestoreHeadsGameTests::ownPieces),
                new DAGameTests.Test("quarry_restore_heads_speed", box, 400, QuarryRestoreHeadsGameTests::speed),
                new DAGameTests.Test("quarry_restore_heads_out_of_blocks", box, 600, QuarryRestoreHeadsGameTests::outOfBlocks),
                new DAGameTests.Test("quarry_restore_heads_save", box, 600, QuarryRestoreHeadsGameTests::save),
                new DAGameTests.Test("quarry_flatten_three_heads", box, 900, QuarryRestoreHeadsGameTests::flattenThreeHeads));
    }

    /** One head's speed in the tests (blocks a second): one block every two ticks. */
    static final double PER_HEAD = 10;
    /** The blocks to fill: 3 pieces of 4 columns, y 1 to 5. */
    static final long BLOCKS = 3 * 4 * 5;

    /** The first and last x (relative to F) of the area: 4 columns of the controller's chunk, then 4 of F. */
    static int x0(Site s) {
        return QuarryOwnModuleGameTests.ownX(s) < 0 ? -4 : 12;
    }

    static int x1(Site s) {
        return x0(s) + 7;
    }

    /** The column with no saved ground (the controller's chunk, z 16). */
    static boolean bare(Site s, int x, int z) {
        boolean own = QuarryOwnModuleGameTests.ownX(s) < 0 ? x < 0 : x > 15;
        return own && z == 16;
    }

    /** The area as the Setup box and its saved ground (grass at y 5) for every column but the bare piece's. */
    static void area(GameTestHelper h, QuarryTile t, Site s) {
        boxInF(h, t, s, x0(s), 1, 15, x1(s), 5, 16);
        QuarryMath.Plan pl = t.planOf(t.setup());
        h.assertValueEqual(pl.total(), 4, "4 pieces");
        int minY = h.getLevel().getMinY(), ay = h.absolutePos(s.inF(0, 5, 0)).getY();
        BlockPos f = h.absolutePos(s.inF(0, 0, 0));
        QuarryRestore.Records r = new QuarryRestore.Records();
        for (int i = 0; i < pl.total(); i++) {
            QuarryMath.Part p = pl.part(i);
            int[] cols = new int[256];
            boolean any = false;
            for (int x = p.x0(); x <= p.x1(); x++)
                for (int z = p.z0(); z <= p.z1(); z++) {
                    if (bare(s, x - f.getX(), z - f.getZ())) continue;
                    cols[QuarryRestore.index(x, z)] = QuarryRestore.pack(ay, minY, 0); // palette 0: grass
                    any = true;
                }
            if (any) r.put(i, cols);
        }
        t.testSetLast(t.setup(), r, h.getLevel().dimension().identifier().toString(), t.getBlockPos().asLong());
    }

    /** The filled columns: grass at y 5, nothing open under it; the bare piece left as it was. */
    static void assertFilled(GameTestHelper h, Site s) {
        for (int x = x0(s); x <= x1(s); x++)
            for (int z = 15; z <= 16; z++) {
                if (bare(s, x, z)) {
                    for (int y = 1; y <= 5; y++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                    continue;
                }
                for (int y = 1; y <= 5; y++) h.assertFalse(h.getBlockState(s.inF(x, y, z)).isAir(), "filled at " + x + "," + y + "," + z);
            }
    }

    /** The one-head speed that gives {@link #PER_HEAD} a head with three heads (each past the first adds 50%). */
    static double total(QuarryTile t) {
        return PER_HEAD * 3 / QuarryMath.headsFactor(3, t.extraHeadPercent());
    }

    /** A Creative quarry (no blocks or power needed) with its Restore and both Extra Heads on, three heads at work. */
    static QuarryTile creative(GameTestHelper h, Site s) {
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testExtraHeadPercent = 50;
        t.testTuning = fast(total(t));
        t.testSource = QuarryRestore.NO_SEED;
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
        ok(h, t.switchModule(null, QuarryModules.Kind.EXTRA_HEAD, true), "Extra Heads on");
        h.assertValueEqual(t.maxHeads(), 3, "three heads");
        return t;
    }

    static boolean distinct(int[] p) {
        return p.length == 3 && p[0] >= 0 && p[1] >= 0 && p[2] >= 0 && p[0] != p[1] && p[1] != p[2] && p[0] != p[2];
    }

    /**
     * Restore only with three heads: each takes its own piece and fills it at once (three pieces at a time), all three
     * are said to put land back (the teal swarm, #574); every piece is filled once, by different heads.
     */
    static void ownPieces(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = creative(h, s);
        area(h, t, s);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> QuarryFixGameTests.press(h, t))
                .thenWaitUntil(() -> h.assertTrue(distinct(t.passPieces()) && t.restored() >= 3, "three heads on their own pieces: " + Arrays.toString(t.passPieces())))
                .thenWaitUntil(() -> {
                    boolean[] r = t.headsRestoringNow();
                    long[] at = t.headBlocksNow();
                    h.assertTrue(r.length == 3 && r[0] && r[1] && r[2], "all three heads put land back: " + Arrays.toString(r));
                    for (int k = 0; k < 3; k++) h.assertTrue(at[k] != QuarryFrame.NO_HEAD, "head " + k + " has a block");
                    h.assertTrue(at[0] != at[1] && at[1] != at[2] && at[0] != at[2], "each on its own block");
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "the three pieces put back");
                    int[] by = t.testPiecesRestored;
                    h.assertValueEqual(by[0] + by[1] + by[2], 4, "every piece once (the bare one too)");
                    for (int k = 0; k < 3; k++) h.assertTrue(by[k] >= 1, "head " + k + " filled a piece: " + Arrays.toString(by));
                })
                .thenSucceed();
    }

    /**
     * The total speed: three heads at one head's speed each put back as many blocks a tick as the one head did at all
     * three heads' speed ({@link QuarryFill#speed}); three equal pieces take as long as that one head took for them.
     */
    static void speed(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = creative(h, s);
        area(h, t, s);
        double perTick = QuarryFill.speed(PER_HEAD, 3) / 20; // the old pass: one head at all three heads' speed
        long[] at = new long[3];
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    QuarryFixGameTests.press(h, t);
                    at[0] = h.getLevel().getGameTime();
                })
                .thenWaitUntil(() -> h.assertTrue(distinct(t.passPieces()) && t.restored() >= 3, "three heads at work"))
                .thenExecute(() -> at[1] = t.restored())
                .thenIdle(20)
                .thenExecute(() -> {
                    long n = t.restored() - at[1];
                    h.assertTrue(Math.abs(n - perTick * 20) <= 3, "in 20 ticks: " + n + " put back, want " + perTick * 20);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    long took = h.getLevel().getGameTime() - at[0];
                    double want = BLOCKS / perTick;
                    h.assertTrue(Math.abs(took - want) <= 8, "the fill took " + took + " ticks, the old pass " + want);
                    h.assertValueEqual(t.restored(), BLOCKS, "all of it");
                })
                .thenSucceed();
    }

    /**
     * A Chaotic quarry (two Extra Heads, the Restore module) with only 25 stone for 60 spots: the heads fill what there
     * is and wait (NO_BLOCKS); each still holds its own piece, the pieces not filled keep their ground and the count is
     * right. More stone: every head carries on with its own piece and all of it is put back once.
     */
    static void outOfBlocks(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryOwnModuleGameTests.quarry(h, s, QuarryMath.CHAOTIC, 40);
        t.testTuning = QuarryRestoreGameTests.cheap(total(t));
        t.testExtraHeadPercent = 50;
        t.testSource = QuarryRestore.NO_SEED;
        BlockPos chest = QuarryOwnModuleGameTests.chest(s);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        QuarryRestoreTabGameTests.fillChest(h, chest, Items.STONE, 25);
        area(h, t, s);
        int[][] keep = {new int[0]};
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.maxHeads(), 3, "three heads");
                    QuarryFixGameTests.both(h, t, chest);
                    QuarryFixGameTests.press(h, t);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "it waits for blocks"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 25L, "the 25 stone put down");
                    int[] p = t.passPieces();
                    h.assertTrue(distinct(p), "each head keeps its own piece: " + Arrays.toString(p));
                    for (int i : p) h.assertTrue(t.records().has(i), "piece " + i + " keeps its ground");
                    h.assertTrue(t.jobOn.get(), "the fill is still on");
                    h.assertTrue(t.restoreMissing() > 0, "spots missing");
                    keep[0] = p;
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 25L, "nothing more while it waits");
                    h.assertTrue(Arrays.equals(t.passPieces(), keep[0]), "the heads keep their pieces while waiting");
                    QuarryRestoreTabGameTests.fillChest(h, chest, Items.STONE, 64);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "each spot once");
                    h.assertValueEqual(t.restoreMissing(), 0, "none missing");
                    int[] by = t.testPiecesRestored;
                    for (int k = 0; k < 3; k++) h.assertTrue(by[k] >= 1, "head " + k + " filled its piece: " + Arrays.toString(by));
                })
                .thenSucceed();
    }

    /**
     * Saved mid pass and loaded: each head's piece comes back. A save from before #593 (no per-head pieces) loads with
     * the built-in head on the piece it named; the others take pieces again, and the fill still puts each spot back once.
     */
    static void save(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = creative(h, s);
        area(h, t, s);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> QuarryFixGameTests.press(h, t))
                .thenWaitUntil(() -> h.assertTrue(distinct(t.passPieces()) && t.restored() >= 6, "three heads at work"))
                .thenExecute(() -> {
                    int[] p = t.passPieces();
                    CompoundTag d = t.save.data(false);
                    h.assertTrue(d.contains("rpass"), "each head's piece is saved");
                    h.assertTrue(!t.save.data(true).contains("rpass"), "not on the dropped controller");
                    t.save.load(d, false);
                    h.assertTrue(Arrays.equals(t.passPieces(), p), "loaded: " + Arrays.toString(t.passPieces()) + " was " + Arrays.toString(p));
                    int[] r = d.getIntArray("restoring").orElseThrow();
                    d.remove("rpass");
                    t.save.load(d, false);
                    int[] q = t.passPieces();
                    h.assertValueEqual(q[0], r[0], "an old save: the built-in head on its piece");
                    h.assertTrue(q[1] < 0 && q[2] < 0, "the others take pieces again: " + Arrays.toString(q));
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "each spot once");
                })
                .thenSucceed();
    }

    /**
     * #586 with three heads: a Chaotic quarry with two Extra Heads flattens low ground over F (stone at y 1, a stone
     * pillar to y 3) to level 3: every column is filled from its ground up, dirt at y 2 and grass on top, as with one head.
     */
    static void flattenThreeHeads(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 1, Blocks.STONE);
        BlockPos pillar = s.inF(15, 0, 15);
        for (int y = 1; y <= 3; y++) h.setBlock(pillar.above(y), Blocks.STONE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = build(h, s, QuarryMath.CHAOTIC, true);
        t.testTuning = QuarryRestoreGameTests.cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(chest, Blocks.CHEST);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryFlattenGameTests.give(h, chest, Items.DIRT, 9, 0);
        QuarryFlattenGameTests.flattenF(h, t, s, 3);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.maxHeads(), 3, "three heads");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            if (x == 15 && z == 15) continue;
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 3, z));
                            QuarryFixGameTests.soil(h, s.inF(x, 2, z));
                            h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                        }
                    h.assertValueEqual(t.restored(), 255L * 2, "every column filled once");
                    h.assertValueEqual(t.restoreMissing(), 0, "nothing missing");
                    h.assertValueEqual(QuarryFlattenGameTests.statusKey(t), "msg.draconicascension.quarry.flatten.done", "the end message");
                })
                .thenSucceed();
    }
}
