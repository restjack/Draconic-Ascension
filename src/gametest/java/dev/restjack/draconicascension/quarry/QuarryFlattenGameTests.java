package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #586: the Flatten shape. Chunk F is shaped as each test needs, a Flatten is marked over exactly F at a level Y, and
 * the quarry (Wyvern, no Restore module: the fill is built in) mines above the level and fills below it from the chest
 * touching a casing. Numbers for a test go on its own block (the fill cap too), never in the shared config.
 */
public final class QuarryFlattenGameTests {
    private QuarryFlattenGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_flatten_cuts", box, 600, QuarryFlattenGameTests::cuts),
                new DAGameTests.Test("quarry_flatten_fills", box, 900, QuarryFlattenGameTests::fills),
                new DAGameTests.Test("quarry_flatten_deep_hole", box, 600, QuarryFlattenGameTests::deepHole),
                new DAGameTests.Test("quarry_flatten_waits_for_blocks", box, 900, QuarryFlattenGameTests::waitsForBlocks),
                new DAGameTests.Test("quarry_flatten_above_land", box, 60, QuarryFlattenGameTests::aboveLand),
                new DAGameTests.Test("quarry_flatten_estimate_from_ground", box, 60, QuarryFlattenGameTests::estimateFromGround));
    }

    /** A Wyvern quarry with power and an empty chest touching a casing (no Restore module). */
    static QuarryTile ready(GameTestHelper h, Site s, BlockPos chest) {
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = QuarryRestoreGameTests.cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(chest, Blocks.CHEST);
        return t;
    }

    /** The Flatten over exactly F (marked), level at F's relative y {@code levelRel}. */
    static void flattenF(GameTestHelper h, QuarryTile t, Site s, int levelRel) {
        BlockPos f = h.absolutePos(s.inF(0, 0, 0)), c = t.getBlockPos();
        int lv = h.absolutePos(s.inF(0, levelRel, 0)).getY();
        QuarryMath.Spec sp = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.FLAT)
                .withBox(QuarryMath.SIDE_MARKED, f.getX() - c.getX(), lv - c.getY(), f.getZ() - c.getZ(), 16, 1, 16);
        ok(h, t.setup(null, sp), "Flatten set");
        h.assertValueEqual(t.setup().mode(), QuarryMath.FLAT, "the Flatten shape");
    }

    static void give(GameTestHelper h, BlockPos chest, net.minecraft.world.item.Item item, int stacks, int from) {
        var c = h.getBlockEntity(chest, ChestBlockEntity.class);
        for (int i = 0; i < stacks; i++) c.setItem(from + i, new ItemStack(item, 64));
    }

    static String statusKey(QuarryTile t) {
        var st = t.status.get();
        return st != null && st.getContents() instanceof TranslatableContents tc ? tc.getKey() : "";
    }

    /** A dirt hill over all of F (y 1 to 5), level at 2: y 3 to 5 are mined, y 2 is the flat top, nothing is filled. */
    static void cuts(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 5, Blocks.DIRT);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        flattenF(h, t, s, 2);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            QuarryFixGameTests.soil(h, s.inF(x, 2, z));
                            for (int y = 3; y <= 5; y++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                        }
                    h.assertValueEqual(t.mined.get(), 16L * 16 * 3, "everything above the level");
                    h.assertValueEqual(t.restored(), 0L, "nothing to fill");
                    h.assertValueEqual(statusKey(t), "msg.draconicascension.quarry.flatten.done", "the end message");
                })
                .thenSucceed();
    }

    /**
     * Low ground over F (stone at y 1; sand at y 1 for x under 4), one stone pillar up to y 3 (the land the level may
     * reach), level at 3: each column is filled from its ground up, dirt at y 2 and the biome's surface on top at y 3:
     * grass, and sand where the column's top was sand. No Restore module is fitted.
     */
    static void fills(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 1, Blocks.STONE);
        for (int x = 0; x < 4; x++) for (int z = 0; z < 16; z++) h.setBlock(s.inF(x, 1, z), Blocks.SAND);
        BlockPos pillar = s.inF(15, 0, 15);
        for (int y = 1; y <= 3; y++) h.setBlock(pillar.above(y), Blocks.STONE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        give(h, chest, Items.DIRT, 8, 0);
        give(h, chest, Items.SAND, 1, 8);
        flattenF(h, t, s, 3);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.activeModules().restore(), "no Restore module");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            if (x == 15 && z == 15) continue;
                            if (x < 4) h.assertBlockPresent(Blocks.SAND, s.inF(x, 3, z));
                            else {
                                h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 3, z));
                                QuarryFixGameTests.soil(h, s.inF(x, 2, z));
                            }
                        }
                    h.assertTrue(t.restored() >= 255L * 2, "every column filled: " + t.restored());
                    h.assertValueEqual(t.restoreMissing(), 0, "nothing missing");
                    h.assertValueEqual(t.testFlatDeep, 0L, "no hole too deep");
                })
                .thenSucceed();
    }

    /**
     * The fill cap (2 on this block): level at 3, stone at y 1 for x under 8 (2 to fill: filled), nothing over the floor
     * for x 8 and up (3 to fill: left open and counted). The job does not stop for them.
     */
    static void deepHole(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 8; x++) for (int z = 0; z < 16; z++) h.setBlock(s.inF(x, 1, z), Blocks.STONE);
        BlockPos pillar = s.inF(0, 0, 0);
        for (int y = 1; y <= 3; y++) h.setBlock(pillar.above(y), Blocks.STONE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        t.testFlatCap = 2;
        give(h, chest, Items.DIRT, 6, 0);
        flattenF(h, t, s, 3);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            if (x == 0 && z == 0) continue;
                            if (x < 8) h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 3, z));
                            else for (int y = 1; y <= 3; y++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                        }
                    h.assertValueEqual(t.testFlatDeep, 8L * 16, "the deep columns counted");
                    h.assertValueEqual(statusKey(t), "msg.draconicascension.quarry.flatten.done.deep", "they are reported");
                })
                .thenSucceed();
    }

    /**
     * Stone at y 1, a pillar to y 2, level at 2, the chest empty: the fill waits ("Waiting for blocks", where it looked on
     * the status line, the job kept); with dirt in the chest it carries on and finishes.
     */
    static void waitsForBlocks(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 1, Blocks.STONE);
        h.setBlock(s.inF(0, 2, 0), Blocks.STONE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        flattenF(h, t, s, 2);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "waits for blocks"))
                .thenExecute(() -> {
                    h.assertTrue(t.jobOn.get(), "the job is kept");
                    h.assertTrue(t.restoreMissing() > 0, "spots missing");
                    h.assertTrue(statusKey(t).startsWith("msg.draconicascension.quarry.restore."), "the status says why: " + statusKey(t));
                    give(h, chest, Items.DIRT, 4, 0);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done once dirt arrived"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) if (x != 0 || z != 0) h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 2, z));
                })
                .thenSucceed();
    }

    /** The highest ground in F is y 1: a level at 3 is refused with a message, at 1 it starts. */
    static void aboveLand(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 1, Blocks.STONE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        flattenF(h, t, s, 3);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual(t.start(null), "flatten.above", "refused above the land");
                    h.assertTrue(!t.jobOn.get(), "no job set");
                    h.assertValueEqual(statusKey(t), "msg.draconicascension.quarry.flatten.above", "the message");
                    flattenF(h, t, s, 1);
                    ok(h, t.start(null), "at the land's top it starts");
                })
                .thenSucceed();
    }

    /**
     * #586 fix: the Setup estimate is read from the ground, not the sky box. F is flat stone at y 1 (the level), a 2 x 2
     * pillar to y 4 (12 blocks to cut) and one column dug to the floor (1 to fill); the air above is free. The sky box
     * would be every cell from the world's top down to the level.
     */
    static void estimateFromGround(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 1, Blocks.STONE);
        for (int x = 3; x <= 4; x++) for (int z = 3; z <= 4; z++) for (int y = 2; y <= 4; y++) h.setBlock(s.inF(x, y, z), Blocks.STONE);
        h.setBlock(s.inF(9, 1, 9), Blocks.AIR);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest);
        flattenF(h, t, s, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    var sl = h.getLevel();
                    QuarryFlatten.Estimate e = t.pass.flatEstimate(sl, t.setup());
                    h.assertTrue(e != null, "a Flatten has an estimate");
                    h.assertValueEqual(e.cut(), 12L, "only the pillar is cut");
                    h.assertValueEqual(e.fill(), 1L, "only the dug column is filled");
                    h.assertValueEqual(e.deep(), 0L, "no hole too deep");
                    h.assertValueEqual(e.unloaded(), 0L, "F is loaded");
                    long sky = 256L * (sl.getMaxY() - h.absolutePos(s.inF(0, 1, 0)).getY());
                    h.assertTrue(e.blocks() * 100 < sky, "far under the sky box: " + e.blocks() + " of " + sky);
                    long each = e.cutOp() / e.cut();
                    h.assertTrue(each > 0, "a cut block costs power");
                    h.assertValueEqual(e.fillOp(), QuarryRestore.blockCost(each, t.moduleCosts().restore()), "the fill at the Restore's cost");
                    // sent to the screen with the outline it is for
                    var tag = t.screen.screenTag(sl);
                    h.assertValueEqual(QuarryFlatten.Estimate.load(tag.getLongArray("flat").orElse(null)), e, "synced");
                    h.assertTrue(java.util.Arrays.equals(tag.getIntArray("flatAt").orElse(new int[0]), t.planOf(t.setup()).bounds()), "for this outline");
                })
                .thenSucceed();
    }
}
