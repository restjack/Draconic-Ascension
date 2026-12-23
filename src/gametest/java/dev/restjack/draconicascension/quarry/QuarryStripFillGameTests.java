package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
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
 * #595: As it digs and Flatten with three heads: the heads mine one piece together, each its strip (#520, #557), then
 * each head fills back the strip it mined at one head's speed (all three show the teal swarm), so the total is the speed
 * the quarry digs, as when the built-in head filled the whole piece at all three heads' speed. The area: a box of F from
 * x 2 to 7 and z 2 to 7, y 1 to 3 (one piece, cut along z into three strips of two rows). Numbers go on the test's own
 * block, never the shared config.
 */
public final class QuarryStripFillGameTests {
    private QuarryStripFillGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_strip_fill_as_it_digs", box, 600, QuarryStripFillGameTests::asItDigs),
                new DAGameTests.Test("quarry_strip_fill_flatten", box, 900, QuarryStripFillGameTests::flatten),
                new DAGameTests.Test("quarry_strip_fill_out_of_blocks", box, 900, QuarryStripFillGameTests::outOfBlocks),
                new DAGameTests.Test("quarry_strip_fill_save", box, 600, QuarryStripFillGameTests::save));
    }

    /** One head's speed in the tests: one block every two ticks. */
    static final double PER_HEAD = QuarryRestoreHeadsGameTests.PER_HEAD;
    /** The blocks of the box: 6 by 6, y 1 to 3. */
    static final long BLOCKS = 6 * 6 * 3;

    /** F filled with {@code block} at y 1 to 3 and the box marked over x 2 to 7, z 2 to 7. */
    static void area(GameTestHelper h, QuarryTile t, Site s, Block block) {
        QuarryGameTests.fillF(h, s, 1, 3, block);
        boxInF(h, t, s, 2, 1, 2, 7, 3, 7);
    }

    static void assertFilled(GameTestHelper h, Site s) {
        for (int x = 2; x <= 7; x++)
            for (int z = 2; z <= 7; z++)
                for (int y = 1; y <= 3; y++) h.assertFalse(h.getBlockState(s.inF(x, y, z)).isAir(), "filled at " + x + "," + y + "," + z);
    }

    /** A Creative quarry (no blocks or power needed) with Restore As it digs and both Extra Heads on, a chest for what it mines. */
    static QuarryTile creative(GameTestHelper h, Site s) {
        QuarryTile t = QuarryRestoreHeadsGameTests.creative(h, s);
        h.setBlock(QuarryOwnModuleGameTests.chest(s), Blocks.CHEST);
        QuarryRestoreTabGameTests.asItDigs(t);
        return t;
    }

    /** All three heads fill back the same piece, each on its own strip. */
    static boolean allOn(QuarryTile t) {
        int[] p = t.stripFillPieces();
        return p.length == 3 && p[0] >= 0 && p[0] == p[1] && p[1] == p[2];
    }

    /**
     * The three heads fill back the strips they mined at once (each said to put land back, on its own block inside its own
     * strip), and the fill takes as long as the built-in head took at all three heads' speed.
     */
    static void asItDigs(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = creative(h, s);
        area(h, t, s, Blocks.DIRT);
        double perTick = QuarryFill.speed(PER_HEAD, 3) / 20; // the old fill: the built-in head at all three heads' speed
        long[] at = new long[2];
        QuarryMath.Part[] strips = new QuarryMath.Part[3];
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(allOn(t), "the fill: " + Arrays.toString(t.stripFillPieces())))
                .thenExecute(() -> {
                    at[0] = h.getLevel().getGameTime();
                    for (int k = 0; k < 3; k++) {
                        strips[k] = t.headStrip(k);
                        h.assertTrue(strips[k] != null, "head " + k + " has a strip");
                    }
                })
                .thenWaitUntil(() -> {
                    boolean[] r = t.headsRestoringNow();
                    long[] b = t.headBlocksNow();
                    h.assertTrue(r.length == 3 && r[0] && r[1] && r[2], "all three heads put land back: " + Arrays.toString(r));
                    for (int k = 0; k < 3; k++) {
                        BlockPos p = BlockPos.of(b[k]);
                        QuarryMath.Part st = strips[k];
                        h.assertTrue(b[k] != QuarryFrame.NO_HEAD && p.getX() >= st.x0() && p.getX() <= st.x1() && p.getZ() >= st.z0() && p.getZ() <= st.z1(),
                                "head " + k + " on its own strip: " + p);
                    }
                })
                .thenExecute(() -> at[1] = t.restored())
                .thenIdle(20)
                .thenExecute(() -> {
                    long n = t.restored() - at[1];
                    h.assertTrue(Math.abs(n - perTick * 20) <= 3, "in 20 ticks: " + n + " put back, want " + perTick * 20);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    long took = h.getLevel().getGameTime() - at[0];
                    double want = BLOCKS / perTick;
                    h.assertTrue(Math.abs(took - want) <= 8, "the fill took " + took + " ticks, the old fill " + want);
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "each spot once");
                    int[] by = t.testPiecesRestored;
                    for (int k = 0; k < 3; k++) h.assertValueEqual(by[k], 1, "head " + k + " filled its strip");
                })
                .thenSucceed();
    }

    /**
     * #586 Flatten with three heads: low ground over F (stone at y 1, a pillar to y 3) to level 3; the three heads fill
     * their strips at once, every column from its ground up, dirt at y 2 and grass on top, as with one head.
     */
    static void flatten(GameTestHelper h) {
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
                .thenWaitUntil(() -> h.assertTrue(allOn(t), "the fill: " + Arrays.toString(t.stripFillPieces())))
                .thenWaitUntil(() -> {
                    boolean[] r = t.headsRestoringNow();
                    h.assertTrue(r.length == 3 && r[0] && r[1] && r[2], "all three heads put land back: " + Arrays.toString(r));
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
                    int[] by = t.testPiecesRestored;
                    for (int k = 0; k < 3; k++) h.assertValueEqual(by[k], 1, "head " + k + " filled its strip");
                    h.assertValueEqual(QuarryFlattenGameTests.statusKey(t), "msg.draconicascension.quarry.flatten.done", "the end message");
                })
                .thenSucceed();
    }

    /**
     * A Chaotic quarry (two Extra Heads, the Restore module, As it digs) digs stone with a Filter that voids the
     * cobblestone, and has only 30 stone for 108 spots: the heads fill what there is and wait (NO_BLOCKS); each still holds its strip of the piece, whose
     * ground is kept. More stone: every head carries on with its strip and all of it is put back once.
     */
    static void outOfBlocks(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = QuarryOwnModuleGameTests.quarry(h, s, QuarryMath.CHAOTIC, 40);
        t.testTuning = QuarryRestoreGameTests.cheap(QuarryRestoreHeadsGameTests.total(t));
        t.testExtraHeadPercent = 50;
        t.testSource = QuarryRestore.NO_SEED;
        BlockPos chest = QuarryOwnModuleGameTests.chest(s);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryOwnModuleGameTests.put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        QuarryModuleGameTests.put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new dev.restjack.draconicascension.laserdrill.LaserFilter.Filter(true, dev.restjack.draconicascension.laserdrill.LaserFilter.CHEST,
                List.of(new dev.restjack.draconicascension.laserdrill.LaserFilter.Rule(0, "minecraft:cobblestone", "", dev.restjack.draconicascension.laserdrill.LaserFilter.VOID)))),
                "filter rules");
        QuarryRestoreTabGameTests.asItDigs(t);
        QuarryRestoreTabGameTests.fillChest(h, chest, Items.STONE, 30);
        area(h, t, s, Blocks.STONE);
        int[][] keep = {new int[0]};
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.maxHeads(), 3, "three heads");
                    QuarryFixGameTests.both(h, t, chest);
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "it waits for blocks"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 30L, "the 30 stone put down");
                    int[] p = t.stripFillPieces();
                    h.assertTrue(allOn(t), "each head keeps its strip: " + Arrays.toString(p));
                    h.assertTrue(t.records().has(p[0]), "the piece keeps its ground");
                    h.assertTrue(t.jobOn.get(), "the job is still on");
                    h.assertTrue(t.restoreMissing() > 0, "spots missing");
                    keep[0] = p;
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 30L, "nothing more while it waits");
                    h.assertTrue(Arrays.equals(t.stripFillPieces(), keep[0]), "the heads keep their strips while waiting");
                    QuarryRestoreTabGameTests.fillChest(h, chest, Items.STONE, 128);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "each spot once");
                    h.assertValueEqual(t.restoreMissing(), 0, "none missing");
                    int[] by = t.testPiecesRestored;
                    for (int k = 0; k < 3; k++) h.assertValueEqual(by[k], 1, "head " + k + " filled its strip");
                })
                .thenSucceed();
    }

    /**
     * Saved mid fill and loaded: each head's strip comes back. A save from before #595 (the built-in head alone filled the
     * piece) loads with every head on its strip again; the fill still puts each spot back once.
     */
    static void save(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = creative(h, s);
        area(h, t, s, Blocks.DIRT);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(allOn(t) && t.restored() >= 9, "three heads at work: " + Arrays.toString(t.stripFillPieces())))
                .thenExecute(() -> {
                    int[] p = t.stripFillPieces();
                    CompoundTag d = t.save.data(false);
                    h.assertTrue(d.contains("rheads") && d.contains("rstrips"), "each head's strip is saved");
                    h.assertTrue(!t.save.data(true).contains("rheads"), "not on the dropped controller");
                    t.save.load(d, false);
                    h.assertTrue(Arrays.equals(t.stripFillPieces(), p), "loaded: " + Arrays.toString(t.stripFillPieces()) + " was " + Arrays.toString(p));
                    int[] r = d.getIntArray("rheads").orElseThrow(); // an old save: only the built-in head fills
                    for (int k = 2; k < r.length; k += 2) {
                        r[k] = -1;
                        r[k + 1] = Integer.MIN_VALUE;
                    }
                    d.putIntArray("rheads", r);
                    d.remove("rstrips");
                    t.save.load(d, false);
                    h.assertTrue(Arrays.equals(t.stripFillPieces(), p), "an old save: every head on its strip: " + Arrays.toString(t.stripFillPieces()));
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    assertFilled(h, s);
                    h.assertValueEqual(t.restored(), BLOCKS, "each spot once");
                })
                .thenSucceed();
    }
}
