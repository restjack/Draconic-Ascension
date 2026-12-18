package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #527: the Restore button ({@link QuarryTile#fillArea}; the redesign made Restore now and the Setup page's Fill this
 * one action): a fill-only pass over the Setup area (no job here), on land dug by hand, so nothing was saved and the
 * seed can't be asked: the ground comes from the land round the area. The first press shows the cost, the second
 * starts it. Numbers go on the test's own block, never the shared config.
 */
public final class QuarryFillGameTests {
    private QuarryFillGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_fill_hand_dug", box, 400, QuarryFillGameTests::handDug),
                new DAGameTests.Test("quarry_fill_dirt_stone", box, 400, QuarryFillGameTests::dirtAndStone),
                new DAGameTests.Test("quarry_fill_keeps_placed", box, 400, QuarryFillGameTests::keepsPlaced),
                new DAGameTests.Test("quarry_fill_stop_resume", box, 1500, QuarryFillGameTests::stopResume));
    }

    /** The hole dug by hand: x and z 4 to 7, y 3 to 5 (48 blocks: grass and two dirt a column). */
    static final int H0 = 4, H1 = 7, HY0 = 3, HY1 = 5, HOLE = 4 * 4 * 3;

    /**
     * Land in F and on the ring just outside it (stone at y 1, dirt 2 to 4, grass at 5; the ring's columns next to the
     * quarry left out), then the hole dug by hand.
     */
    static void land(GameTestHelper h, Site s) {
        floor(h);
        for (int x = -1; x <= 16; x++)
            for (int z = -1; z <= 16; z++) {
                BlockPos p = s.inF(x, 1, z);
                if (Math.abs(p.getX() - s.controller().getX()) <= 1 && Math.abs(p.getZ() - s.controller().getZ()) <= 1) continue;
                h.setBlock(p, Blocks.STONE);
                for (int y = 2; y <= 4; y++) h.setBlock(s.inF(x, y, z), Blocks.DIRT);
                h.setBlock(s.inF(x, 5, z), Blocks.GRASS_BLOCK);
            }
        for (int x = H0; x <= H1; x++)
            for (int z = H0; z <= H1; z++)
                for (int y = HY0; y <= HY1; y++) h.setBlock(s.inF(x, y, z), Blocks.AIR);
    }

    /** A quarry with the Restore module on, the lane over F down to y 1 as its Setup area, and no seed. */
    static QuarryTile ready(GameTestHelper h, Site s, int tier, double speed) {
        QuarryTile t = build(h, s, tier, true);
        t.testTuning = fast(speed);
        t.testSource = QuarryRestore.NO_SEED;
        QuarryGameTests.laneToF(h, t, s, 1);
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
        return t;
    }

    static boolean inHole(int x, int z) {
        return x >= H0 && x <= H1 && z >= H0 && z <= H1;
    }

    /** F as the land was before the hole: grass on top, dirt under it (or grass greened in the fill), stone at y 1. */
    static void assertLand(GameTestHelper h, Site s, BlockPos keep) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                for (int y = 2; y <= 4; y++) if (!s.inF(x, y, z).equals(keep)) QuarryFixGameTests.soil(h, s.inF(x, y, z));
                if (!s.inF(x, 5, z).equals(keep)) h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
            }
    }

    /** Presses Restore: the first press shows the cost ({@code blocks} to place), the second starts the fill. */
    static void press(GameTestHelper h, QuarryTile t, long blocks) {
        h.assertValueEqual(t.fillArea(null), "fill.ask", "the first press shows the cost");
        h.assertTrue(t.fillAskNow() != null, "the cost is kept for the screen");
        h.assertValueEqual(t.fillAskNow().blocks(), blocks, "blocks to place");
        h.assertFalse(t.jobOn.get(), "nothing starts on the first press");
        ok(h, t.fillArea(null), "the second press starts it");
        h.assertTrue(t.jobOn.get() && t.running.get(), "the fill runs as a job");
    }

    /**
     * (1) A hole dug by hand inside the area, no job: Restore (Original) fills it to match the land round it: grass on
     * top, dirt under it, nothing mined, only the hole's 48 blocks put down.
     */
    static void handDug(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        QuarryTile t = ready(h, s, QuarryMath.CREATIVE, 400);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.restoreSettings().solid(), "Like before by default");
                    press(h, t, HOLE);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    assertLand(h, s, null);
                    h.assertValueEqual(t.restored(), (long) HOLE, "only the hole filled");
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
                    h.assertValueEqual(t.testOnlyLevel, 1, "level ground from the land round it (nothing saved, no seed)");
                    h.assertValueEqual(t.testFillSolid, 0, "not Dirt and stone");
                    h.assertTrue(t.fillJob.get(), "the Jobs tab shows the fill");
                    h.assertValueEqual(t.filled.get(), (long) HOLE, "Filled: all of it");
                    h.assertValueEqual(t.fillTotal.get(), (long) HOLE, "of the cost's count");
                })
                .thenSucceed();
    }

    /**
     * (2) Fill with Dirt and stone, and only stone fed: the cost first says all 48 are missing; with 32 stone and 16
     * cobblestone in the chest the hole fills with stone from it (the grass and dirt spots too: only stone gives only
     * stone; cobble places stone), grass and dirt elsewhere untouched.
     */
    static void dirtAndStone(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        h.setBlock(chest, Blocks.CHEST);
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = QuarryRestoreGameTests.cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        QuarryGameTests.laneToF(h, t, s, 1);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.startSequence().thenIdle(2)
                .thenExecute(() -> {
                    QuarryFixGameTests.both(h, t, chest);
                    ok(h, t.setRestore(null, t.restoreSettings().withFillWith(QuarryRestoreSettings.FILL_DIRT_STONE)), "Fill with Dirt and stone");
                    h.assertValueEqual(t.fillArea(null), "fill.ask", "the cost first");
                    h.assertValueEqual(t.fillAskNow().blocks(), (long) HOLE, "48 to place");
                    h.assertValueEqual(t.fillAskNow().missing(), (long) HOLE, "none in storage yet");
                    h.assertTrue(t.fillAskNow().op() > 0, "it costs power");
                    ChestBlockEntity c = h.getBlockEntity(chest, ChestBlockEntity.class);
                    c.setItem(0, new ItemStack(Items.STONE, 32));
                    c.setItem(1, new ItemStack(Items.COBBLESTONE, 16));
                    ok(h, t.fillArea(null), "the second press starts it");
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            if (inHole(x, z)) for (int y = HY0; y <= HY1; y++) h.assertBlockPresent(Blocks.STONE, s.inF(x, y, z));
                            else h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
                        }
                    h.assertValueEqual(t.restored(), (long) HOLE, "all 48 put down");
                    h.assertValueEqual(t.restoreMissing(), 0, "none missing");
                    h.assertValueEqual(t.testFillSolid, 1, "the piece filled solid (Dirt and stone)");
                    h.assertTrue(h.getBlockEntity(chest, ChestBlockEntity.class).isEmpty(), "the chest's stone used");
                })
                .thenSucceed();
    }

    /** (3) A block a player put in the hole (glass at y 4) stays; the air under it and round it is filled. */
    static void keepsPlaced(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        BlockPos glass = s.inF(5, 4, 5);
        h.setBlock(glass, Blocks.GLASS);
        QuarryTile t = ready(h, s, QuarryMath.CREATIVE, 400);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> press(h, t, HOLE - 1))
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    h.assertBlockPresent(Blocks.GLASS, glass);
                    assertLand(h, s, glass);
                    h.assertValueEqual(t.restored(), (long) HOLE - 1, "all but the glass");
                })
                .thenSucceed();
    }

    /**
     * (4) Stop then resume: a fill of the whole top (768 blocks, slow) is stopped part way and puts nothing down while
     * stopped; Restore again carries it on (like Resume) and it finishes.
     */
    static void stopResume(GameTestHelper h) {
        Site s = site(h);
        land(h, s);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int y = HY0; y <= HY1; y++) h.setBlock(s.inF(x, y, z), Blocks.AIR);
        QuarryTile t = ready(h, s, QuarryMath.CREATIVE, 40);
        long all = 16 * 16 * 3;
        long[] atStop = {0};
        h.startSequence().thenIdle(2)
                .thenExecute(() -> press(h, t, all))
                .thenWaitUntil(() -> h.assertTrue(t.restored() > 0, "filling"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    atStop[0] = t.restored();
                    h.assertTrue(atStop[0] < all, "stopped part way: " + atStop[0]);
                    h.assertTrue(t.jobOn.get() && !t.running.get(), "the fill is kept");
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), atStop[0], "nothing put down while stopped");
                    ok(h, t.fillArea(null), "Restore carries the stopped fill on");
                    h.assertTrue(t.running.get(), "running again");
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    assertLand(h, s, null);
                    h.assertValueEqual(t.restored(), all, "all of it");
                })
                .thenSucceed();
    }
}
