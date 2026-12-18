package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.SeedTerrain;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.put;

/**
 * #511 follow-up: the Restore module's restore pass ({@link QuarryRestore}), #527 redesign: with Put land back As it
 * digs. Each test mines chunk F of land (stone at y 1, dirt 2 to 4, grass at 5), then the pass fills it back from the
 * chest: the plain shape where the seed can't be asked, the seed copy's shape (its cave stays open) where it agrees,
 * dirt only (it fills with dirt, waits for blocks, carries on), and the cost of each block put back. Numbers for a test
 * go on its own block, never in the shared config.
 */
public final class QuarryRestoreGameTests {
    private QuarryRestoreGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x6x32;
        return List.of(
                new DAGameTests.Test("quarry_restore_refills", box, 600, QuarryRestoreGameTests::refills),
                new DAGameTests.Test("quarry_restore_seed_shape", box, 600, QuarryRestoreGameTests::seedShape),
                new DAGameTests.Test("quarry_restore_dirt_only", box, 900, QuarryRestoreGameTests::dirtOnly),
                new DAGameTests.Test("quarry_restore_cost", DAGameTests.AIR_32x4x32, 300, QuarryRestoreGameTests::cost));
    }

    /** Land in F: stone at y 1, dirt 2 to 4, grass at 5 (1,280 blocks). */
    static void land(GameTestHelper h, Site s) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                h.setBlock(s.inF(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 4; y++) h.setBlock(s.inF(x, y, z), Blocks.DIRT);
                h.setBlock(s.inF(x, 5, z), Blocks.GRASS_BLOCK);
            }
    }

    /** Tuning with cheap blocks (the land fits the buffer) at {@code speed} blocks a second. */
    static QuarryMath.Tuning cheap(double speed) {
        QuarryMath.Tuning u = fast(speed);
        long[] op = new long[QuarryMath.TIERS];
        java.util.Arrays.fill(op, 100L);
        return new QuarryMath.Tuning(u.chunkLoading(), u.onlyOwnerOnline(), u.maxChunks(), u.speed(), op, u.feePercent(), u.laneWidth(), u.buffer(),
                u.input(), u.boxSide(), u.forgottenDays());
    }

    /** A formed Wyvern quarry with the Restore module, a chest touching a casing, set to mine F down to y 1. */
    static QuarryTile ready(GameTestHelper h, Site s, BlockPos chest, SeedTerrain.Source src) {
        QuarryTile t = build(h, s, QuarryMath.WYVERN, true);
        t.testTuning = cheap(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = src;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(chest, Blocks.CHEST);
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        QuarryRestoreTabGameTests.asItDigs(t);
        return t;
    }

    static void assertLand(GameTestHelper h, Site s, @Nullable BlockPos keep, java.util.function.BiPredicate<Integer, Integer> cave) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                for (int y = 2; y <= 4; y++) {
                    if (y == 2 && cave.test(x, z)) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                    else QuarryFixGameTests.soil(h, s.inF(x, y, z));
                }
                if (!s.inF(x, 5, z).equals(keep)) h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
            }
    }

    /**
     * No seed (another generator, say): the mined chunk is filled back as the plain shape of the ground kept before
     * mining: grass on top, three dirt, stone (from the cobblestone it dug: cobble places stone). A block placed in the
     * hole while the pass runs stays (only air is filled). The blocks put back show the head's beam and their sound, and
     * (#574) the head's block goes out as one it puts back.
     */
    static void refills(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest, QuarryRestore.NO_SEED);
        BlockPos glass = s.inF(0, 5, 0);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.RESTORING, "the restore pass"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 1_280L, "all of it mined first");
                    int[] rec = t.records().get(0);
                    h.assertTrue(rec != null, "kept");
                    int minY = h.getLevel().getMinY(), want = h.absolutePos(s.inF(0, 5, 0)).getY();
                    StringBuilder bad = new StringBuilder();
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        BlockPos a = h.absolutePos(s.inF(x, 5, z));
                        int g = QuarryRestore.y(rec[QuarryRestore.index(a.getX(), a.getZ())], minY);
                        if (g != want && bad.length() < 300) bad.append(x).append(',').append(z).append('=').append(g).append(' ');
                    }
                    h.assertTrue(bad.length() == 0, "kept ground want " + want + ": " + bad);
                    h.assertBlockPresent(Blocks.AIR, glass);
                    h.setBlock(glass, Blocks.GLASS); // a player builds in the hole
                })
                .thenWaitUntil(() -> { // #574: the head works the put-back blocks as it worked the mined ones, in teal
                    boolean[] r = t.headsRestoringNow();
                    long[] at = t.headBlocksNow();
                    h.assertTrue(r.length == 1 && r[0] && at[0] != QuarryFrame.NO_HEAD, "the head is said to put land back");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    assertLand(h, s, glass, (x, z) -> false);
                    h.assertBlockPresent(Blocks.GLASS, glass);
                    h.assertValueEqual(t.restored(), 1_279L, "1,279 put back (not under the glass)");
                    h.assertValueEqual(t.restoreMissing(), 0, "none short");
                    h.assertValueEqual(t.testRestoreShape, 1, "the plain shape");
                    h.assertValueEqual(countIn(h, chest, Items.DIRT), 1, "the dirt the glass saved");
                    h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 0, "the stone went back");
                    h.assertTrue(key(t).endsWith("restore.done"), "status: " + key(t));
                    h.assertTrue(t.testFillFx > 0, "the beam and sound went with the blocks");
                    h.assertTrue(t.testFillFx <= 1 + 1_279 / QuarryFill.FX_GAP, "at a capped rate: " + t.testFillFx);
                })
                .thenSucceed();
    }

    /**
     * The seed copy agrees with the ground kept before mining: the pass fills the seed's shape, so the copy's cave (x 0
     * to 3 at y 2) stays open. The cave is shut in (dirt over it, stone under it), so vanilla grass spread can't
     * reach it: the result does not depend on random ticks or where the test lands.
     */
    static void seedShape(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        BlockPos f = h.absolutePos(s.inF(0, 0, 0));
        int fx = f.getX(), fz = f.getZ(), y0 = f.getY();
        SeedTerrain.Copy copy = new SeedTerrain.Copy() {
            @Override
            public BlockState at(int x, int y, int z) {
                int rx = x - fx, rz = z - fz, ry = y - y0;
                if (ry > 5) return Blocks.AIR.defaultBlockState();
                if (ry == 5) return Blocks.GRASS_BLOCK.defaultBlockState();
                if (ry == 2 && rx >= 0 && rx < 4 && rz >= 0 && rz < 16) return Blocks.AIR.defaultBlockState(); // a cave
                return Blocks.STONE.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return y0 + 5;
            }
        };
        QuarryTile t = ready(h, s, chest, new SeedTerrain.Source() {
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
                return LaserRestore.Verdict.UNSURE; // the quarry asks the kept ground instead
            }
        });
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    assertLand(h, s, null, (x, z) -> x < 4);
                    h.assertValueEqual(t.testRestoreSeed, 1, "the seed's shape");
                    h.assertValueEqual(t.restored(), 1_280L - 64, "all but the cave");
                    h.assertValueEqual(countIn(h, chest, Items.DIRT), 64, "the cave's dirt left over");
                })
                .thenSucceed();
    }

    /**
     * Dirt only (the Filter voids the cobblestone): the 1,024 dirt it dug fill from the bottom up, the stone layer too
     * (with dirt), and the grass layer waits for blocks ("Waiting for blocks", the job kept). With 256 dirt more in the
     * chest it carries on and the top comes back as grass. Nothing is made from nothing.
     */
    static void dirtOnly(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        land(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, chest, QuarryRestore.NO_SEED);
        put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.CHEST, List.of(new LaserFilter.Rule(0, "minecraft:cobblestone", "", LaserFilter.VOID)))),
                "filter rules");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_BLOCKS, "waits for blocks"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            QuarryFixGameTests.soil(h, s.inF(x, 1, z)); // only dirt fed: the stone layer is dirt
                            QuarryFixGameTests.soil(h, s.inF(x, 4, z));
                            h.assertBlockPresent(Blocks.AIR, s.inF(x, 5, z));
                        }
                    h.assertValueEqual(t.restored(), 1_024L, "the dirt it had put back");
                    h.assertValueEqual(t.restoreMissing(), 256, "the grass layer waits");
                    h.assertTrue(t.jobOn.get(), "the job is kept");
                    var c = h.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
                    for (int i = 0; i < 4; i++) c.setItem(i, new net.minecraft.world.item.ItemStack(Items.DIRT, 64));
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done once more arrived"))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
                    h.assertValueEqual(t.restored(), 1_280L, "all back");
                    h.assertValueEqual(countIn(h, chest, Items.DIRT), 0, "every dirt used");
                })
                .thenSucceed();
    }

    /**
     * Each block put back costs {@code moduleCost.restore} percent of a block (10%: 510 OP a block one chunk away on a
     * Drake one), and Restore adds nothing to the blocks mined. With power for two, it puts two back and waits.
     */
    static void cost(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        h.setBlock(chest, Blocks.CHEST);
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_restore");
        QuarryRestoreTabGameTests.asItDigs(t);
        h.assertValueEqual(t.modulePercent(), 0, "Restore adds nothing to a mined block");
        long mine = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1), place = QuarryRestore.blockCost(mine, 10);
        h.assertValueEqual(place, 510L, "10% of 5,100 OP");
        t.energy.modifyEnergyStored(4 * mine + 2 * place + 5 - t.energy.getOPStored());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    h.assertValueEqual(t.restored(), 2L, "two put back");
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.energy.getOPStored(), 5L, "4 mined and 2 put back paid for");
                    t.energy.modifyEnergyStored(2 * place);
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 4L, "all four back");
                    h.assertValueEqual(t.energy.getOPStored(), 5L, "510 OP each");
                    for (int i = 0; i < 4; i++) QuarryFixGameTests.soil(h, s.inF(i, 1, 0));
                })
                .thenSucceed();
    }

    private static String key(QuarryTile t) {
        return t.status.get().getContents() instanceof TranslatableContents tc ? tc.getKey() : "";
    }
}
