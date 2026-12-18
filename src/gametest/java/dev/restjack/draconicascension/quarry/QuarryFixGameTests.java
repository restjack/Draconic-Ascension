package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.quarry;

/**
 * #519: fixes from the owner's in-game test of the Crystal Quarry. Numbers for a test go on its own block
 * ({@link QuarryTile#testTuning} and the other test fields), never in the shared config.
 */
public final class QuarryFixGameTests {
    private QuarryFixGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_fix_chunk_count", box, 100, QuarryFixGameTests::chunkCount),
                new DAGameTests.Test("quarry_fix_power_meter", box, 300, QuarryFixGameTests::powerMeter),
                new DAGameTests.Test("quarry_fix_storage_room", box, 400, QuarryFixGameTests::storageRoom),
                new DAGameTests.Test("quarry_fix_lake_hole", box, 400, QuarryFixGameTests::lakeHole),
                new DAGameTests.Test("quarry_fix_restore_pond", box, 900, QuarryFixGameTests::restorePond),
                new DAGameTests.Test("quarry_fix_restore_saved", DAGameTests.AIR_32x6x32, 900, QuarryFixGameTests::restoreSaved),
                new DAGameTests.Test("quarry_fix_restore_seed", DAGameTests.AIR_32x6x32, 400, QuarryFixGameTests::restoreSeed),
                new DAGameTests.Test("quarry_fix_restore_level", DAGameTests.AIR_32x6x32, 400, QuarryFixGameTests::restoreLevel),
                new DAGameTests.Test("quarry_fix_restore_seed_pit", DAGameTests.AIR_32x6x32, 400, QuarryFixGameTests::restoreSeedPit),
                new DAGameTests.Test("quarry_fix_ground_untagged", box, 20, QuarryFixGameTests::groundUntagged),
                new DAGameTests.Test("quarry_fix_restore_cost", box, 400, QuarryFixGameTests::restoreCost));
    }

    /**
     * Item 3: a 16 x 16 x 16 box off the chunk grid touches 4 chunks. The Setup estimate, the cap and the job's count
     * agree on 4 (it was "1 of 144" on Setup and "4/4" on the Jobs tab); with a cap of 3 it is refused, saying 4.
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
                    h.assertValueEqual(t.total.get(), 4, "the Jobs tab's count: 4");
                    ok(h, t.stop(null), "Stop");
                    ok(h, t.clear(null), "Clear");
                })
                .thenSucceed();
    }

    /**
     * Item 1: a Drake quarry's store really fills and drains, in the numbers its screen reads (the store's stored,
     * capacity and I/O, synced with it, and {@link QuarryTile#drawNow}). Empty, then 20,000 OP a tick into a casing for
     * 10 ticks: 200,000 stored and the input shows. Mining dirt: the store goes down by the blocks' cost and the draw
     * shows; with the job stopped the draw falls back to 0.
     */
    static void powerMeter(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 4);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
        long each = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1);
        BlockPos casing = h.absolutePos(s.backCasing());
        h.startSequence()
                .thenIdle(25) // emptying it counted as a draw: the tracker's second goes by
                .thenExecute(() -> {
                    h.assertValueEqual(t.energy.getOPStored(), 0L, "empty");
                    h.assertValueEqual(t.drawNow(), 0L, "no draw");
                    h.assertValueEqual(t.energy.getMaxOPStored(), QuarryMath.buffer(t.testTuning, QuarryMath.DRAKE), "the bar's capacity is the tier's store");
                    h.assertTrue(QuarryMath.input(t.testTuning, QuarryMath.DRAKE) == 20_000L, "Drake takes 20,000 OP a tick");
                })
                .thenExecuteFor(10, () -> {
                    var op = h.getLevel().getCapability(CapabilityOP.OP, casing, Direction.UP);
                    h.assertTrue(op != null, "power goes in through a casing");
                    h.assertValueEqual(op.receiveOP(1_000_000, false), 20_000L, "20,000 OP a tick");
                })
                .thenExecute(() -> {
                    h.assertValueEqual(t.energy.getOPStored(), 200_000L, "it filled");
                    h.assertTrue(t.inputNow() > 0, "the I/O shows the power coming in: " + t.inputNow());
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 8, "mining"))
                .thenExecute(() -> {
                    long mined = t.mined.get();
                    h.assertValueEqual(t.energy.getOPStored(), 200_000L - mined * each, "it drained by the blocks mined");
                    h.assertTrue(t.drawNow() > 0, "the draw shows: " + t.drawNow());
                    ok(h, t.stop(null), "Stop");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.drawNow(), 0L, "no draw once stopped"))
                .thenSucceed();
    }

    /**
     * Item 4: the owner saw "the storage is full" at Mined 5, Held 1, with one Out chest. The same setup here (a lake in
     * a 16 x 16 box, one chest beside a casing, the real speed) must never wait for room and must end with every drop
     * in the chest.
     */
    static void storageRoom(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        fillF(h, s, 1, 1, Blocks.SAND);
        fillF(h, s, 2, 2, Blocks.DIRT);
        for (int x = 3; x < 13; x++) for (int z = 3; z < 13; z++) h.setBlock(s.inF(x, 2, z), Blocks.WATER);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = null;
        Direction d = s.dir() == QuarryMath.EAST ? Direction.EAST : Direction.WEST;
        BlockPos chest = s.controller().relative(d, 2);
        h.setBlock(chest, Blocks.CHEST);
        QuarryMath.Spec sp = t.setup().withMode(QuarryMath.BOX).onSide(s.dir()).resized(16, 2, 16);
        ok(h, t.setup(null, sp.withBox(sp.side(), sp.bx(), 0, sp.bz(), 16, 2, 16)), "box");
        boolean[] full = {false};
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    full[0] |= t.stateNow() == QuarryMath.State.OUTPUT_FULL;
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the job");
                })
                .thenExecute(() -> {
                    h.assertFalse(full[0], "The quarry waited for room with an Out chest beside it");
                    h.assertValueEqual(t.pending().size(), 0, "held stacks");
                    h.assertTrue(t.mined.get() > 5, "More than 5 blocks mined");
                    var inv = (net.minecraft.world.Container) h.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
                    h.assertFalse(inv.isEmpty(), "The chest got the drops");
                })
                .thenSucceed();
    }

    /**
     * Item 2: a box over two chunks with a lake in it and one water source just outside its east edge. Water from the
     * chunk not yet mined runs into the first pit and is frozen there; at the end every such plug is mined, so the box
     * ends as an empty hole with only the one edge spot sealed.
     */
    static void lakeHole(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        int x0 = s.f().getX() >= 4 ? -4 : 12, x1 = x0 + 7, z0 = 0, z1 = 5; // crosses a chunk line, clear of the quarry
        for (int x = x0 - 2; x <= x1 + 2; x++)
            for (int z = z0; z <= z1 + 1; z++)
                for (int y = 1; y <= 2; y++) h.setBlock(s.inF(x, y, z), Blocks.DIRT);
        for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) h.setBlock(s.inF(x, 2, z), Blocks.WATER);
        BlockPos outside = s.inF(x1 + 1, 2, 2), seal = s.inF(x1, 2, 2);
        h.setBlock(outside, Blocks.WATER);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 400);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        boxInF(h, t, s, x0, 1, z0, x1, 2, z1);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(40)
                .thenExecute(() -> {
                    h.assertTrue(QuarryLiquidGameTests.waterSource(h, outside), "the water outside is untouched");
                    h.assertBlockPresent(Blocks.PACKED_ICE, seal);
                    for (int x = x0; x <= x1; x++)
                        for (int z = z0; z <= z1; z++)
                            for (int y = 1; y <= 2; y++) {
                                BlockPos p = s.inF(x, y, z);
                                if (!p.equals(seal)) h.assertBlockPresent(Blocks.AIR, p);
                            }
                    h.assertValueEqual(t.testPlugsKept, 1, "plugs kept (the edge seal)");
                    h.assertTrue(t.testPlugsMined > 0, "Ice frozen inside the pit was mined: " + t.testPlugsMined);
                })
                .thenSucceed();
    }

    /**
     * #577: a box over two chunks with a pond in it that runs on past its east edge. Restore (As it digs) puts the
     * ground back, then the water where the pond was; the edge seals the quarry froze against the water outside become
     * water again, so the pond joins up and no ice is left.
     */
    static void restorePond(GameTestHelper h) {
        Site s = site(h);
        floor(h);
        int x0 = s.f().getX() >= 4 ? -4 : 12, x1 = x0 + 7, z0 = 0, z1 = 5;
        for (int x = x0 - 2; x <= x1 + 3; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++)
                for (int y = 1; y <= 2; y++) h.setBlock(s.inF(x, y, z), Blocks.DIRT);
        for (int x = x0 + 1; x <= x1 + 2; x++) for (int z = z0 + 1; z < z1; z++) h.setBlock(s.inF(x, 2, z), Blocks.WATER);
        QuarryTile t = quarry(h, s, QuarryMath.WYVERN, 400);
        t.testTuning = QuarryRestoreGameTests.cheap(400);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        QuarryRestoreTabGameTests.asItDigs(t);
        boxInF(h, t, s, x0, 1, z0, x1, 2, z1);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(20)
                .thenExecute(() -> {
                    h.assertTrue(t.testSealsJoined > 0, "edge seals turned back into water: " + t.testSealsJoined);
                    for (int x = x0; x <= x1; x++)
                        for (int z = z0; z <= z1; z++) {
                            soil(h, s.inF(x, 1, z));
                            BlockPos p = s.inF(x, 2, z);
                            h.assertTrue(!h.getBlockState(p).is(Blocks.PACKED_ICE), "ice left at " + p);
                            if (x > x0 && z > z0 && z < z1) h.assertTrue(QuarryLiquidGameTests.waterSource(h, p), "the pond is water again at " + p);
                            else soil(h, p);
                        }
                    for (int z = z0 + 1; z < z1; z++) h.assertTrue(QuarryLiquidGameTests.waterSource(h, s.inF(x1 + 1, 2, z)), "the water outside stays");
                })
                .thenSucceed();
    }

    /**
     * Dirt, or grass: a layer filled before the one above it may green over in a random tick while still open (grass under
     * a block turns back to dirt only later), and grass next to the test can spread onto placed dirt before the check.
     * Every quarry GameTest that expects dirt after a restore or fill checks with this (#539).
     */
    static void soil(GameTestHelper h, BlockPos p) {
        var b = h.getBlockState(p);
        h.assertTrue(b.is(Blocks.DIRT) || b.is(Blocks.GRASS_BLOCK), "dirt at " + p + ": " + b);
    }

    /** Dirt or grass at {@code p}, for counting dirt left in place: grass may spread onto it before the count. */
    static boolean isSoil(GameTestHelper h, BlockPos p) {
        var b = h.getBlockState(p);
        return b.is(Blocks.DIRT) || b.is(Blocks.GRASS_BLOCK);
    }

    /** Neither dirt nor grass at {@code p}: dirt mined away, and not greened over while left in place. */
    static void noSoil(GameTestHelper h, BlockPos p) {
        h.assertTrue(!isSoil(h, p), "no dirt at " + p + ": " + h.getBlockState(p));
    }

    /** The chest touching the casings at {@code chest} set to Both, so the fill can take from it. */
    static void both(GameTestHelper h, QuarryTile t, BlockPos chest) {
        BlockPos a = h.absolutePos(chest), c = t.getBlockPos();
        h.assertTrue(t.stepSide(null, QuarrySides.key(a.getX() - c.getX(), a.getY() - c.getY(), a.getZ() - c.getZ()), 1) == null, "chest set to Both");
    }

    /**
     * Item 6, saved ground: a job mines F with the Restore module switched off; the Restore button (#527 redesign: it
     * was Restore now) then fills it back from the ground the quarry saved (no seed here), with the dug items from the
     * chest, mining nothing. A block a player put in the hole stays.
     */
    static void restoreSaved(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryRestoreGameTests.land(h, s);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = QuarryRestoreGameTests.ready(h, s, chest, QuarryRestore.NO_SEED);
        BlockPos glass = s.inF(0, 5, 0);
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore off");
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the dig"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 1_280L, "all mined");
                    h.assertTrue(t.hasLast.get(), "Restore now is offered");
                    h.setBlock(glass, Blocks.GLASS); // a player builds in the hole
                    both(h, t, chest);
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
                    t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
                    press(h, t);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    QuarryRestoreGameTests.assertLand(h, s, glass, (x, z) -> false);
                    h.assertBlockPresent(Blocks.GLASS, glass);
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined by the fill");
                    h.assertValueEqual(t.restored(), 1_279L, "all but under the glass");
                    h.assertValueEqual(t.testOnlySaved, 1, "from the saved ground");
                    h.assertValueEqual(t.testOnlySeed + t.testOnlyLevel, 0, "no other source");
                })
                .thenSucceed();
    }

    /** A Creative quarry with Restore on and the lane over F down to y 1 as its Setup area, and {@code src} for the seed. */
    static QuarryTile fillOnly(GameTestHelper h, Site s, dev.restjack.draconicascension.laserdrill.SeedTerrain.Source src) {
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(400);
        t.testSource = src;
        QuarryGameTests.laneToF(h, t, s, 1);
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
        return t;
    }

    /** #527 redesign: the Restore button pressed twice (the cost, then the start); the fill runs as a job. */
    static void press(GameTestHelper h, QuarryTile t) {
        h.assertValueEqual(t.fillArea(null), "fill.ask", "the first press shows the cost");
        ok(h, t.fillArea(null), "the second press starts it");
        h.assertTrue(t.jobOn.get() && t.running.get(), "the fill runs");
    }

    /**
     * Item 6, the seed: an empty F (dug by someone else, so nothing saved) is filled from the seed's copy when its
     * check agrees: grass at y 5, dirt under it (the Restore tab's Dirt and stone), stone at y 1, the copy's cave at y
     * 2 (x 0 to 3) left open.
     */
    static void restoreSeed(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos f = h.absolutePos(s.inF(0, 0, 0));
        int fx = f.getX(), fz = f.getZ(), y0 = f.getY();
        var copy = new dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy() {
            @Override
            public net.minecraft.world.level.block.state.BlockState at(int x, int y, int z) {
                int rx = x - fx, rz = z - fz, ry = y - y0;
                if (ry > 5) return Blocks.AIR.defaultBlockState();
                if (ry == 5) return Blocks.GRASS_BLOCK.defaultBlockState();
                if (ry == 2 && rx >= 0 && rx < 4 && rz >= 0 && rz < 16) return Blocks.AIR.defaultBlockState();
                return Blocks.STONE.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return y0 + 5;
            }
        };
        QuarryTile t = fillOnly(h, s, new dev.restjack.draconicascension.laserdrill.SeedTerrain.Source() {
            @Override
            public boolean supported() {
                return true;
            }

            @Override
            public dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy copy(int cx, int cz) {
                return copy;
            }

            @Override
            public boolean failed(int cx, int cz) {
                return false;
            }

            @Override
            public dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict verdict(net.minecraft.server.level.ServerLevel level, int cx, int cz) {
                return dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.OK;
            }
        });
        h.startSequence().thenIdle(2)
                .thenExecute(() -> press(h, t))
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
                            h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                            for (int y = 2; y <= 4; y++) {
                                if (y == 2 && x < 4) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                                else soil(h, s.inF(x, y, z));
                            }
                        }
                    h.assertValueEqual(t.testOnlySeed, 1, "from the seed");
                    h.assertValueEqual(t.testOnlySaved + t.testOnlyLevel, 0, "no other source");
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
                })
                .thenSucceed();
    }

    /**
     * #589: a mined pit (F empty, nothing saved) whose own seed check can't tell (UNSURE: the pit is below the seed's
     * top everywhere): the check against the undug ring round the area agrees, so F is filled from the seed copy, not
     * level ground.
     */
    static void restoreSeedPit(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos f = h.absolutePos(s.inF(0, 0, 0)), c = s.controller();
        int y0 = f.getY();
        for (int x = -1; x <= 16; x++)
            for (int z = -1; z <= 16; z++) {
                if (x >= 0 && x < 16 && z >= 0 && z < 16) continue;
                BlockPos col = s.inF(x, 0, z);
                if (Math.abs(col.getX() - c.getX()) <= 1 && Math.abs(col.getZ() - c.getZ()) <= 1) continue; // the quarry
                for (int y = 1; y <= 4; y++) h.setBlock(s.inF(x, y, z), Blocks.STONE);
                h.setBlock(s.inF(x, 5, z), Blocks.GRASS_BLOCK);
            }
        var copy = new dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy() {
            @Override
            public net.minecraft.world.level.block.state.BlockState at(int x, int y, int z) {
                int ry = y - y0;
                return ry > 5 ? Blocks.AIR.defaultBlockState() : ry == 5 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
            }

            @Override
            public int top(int x, int z) {
                return y0 + 5;
            }
        };
        QuarryTile t = fillOnly(h, s, new dev.restjack.draconicascension.laserdrill.SeedTerrain.Source() {
            @Override
            public boolean supported() {
                return true;
            }

            @Override
            public dev.restjack.draconicascension.laserdrill.SeedTerrain.Copy copy(int cx, int cz) {
                return copy;
            }

            @Override
            public boolean failed(int cx, int cz) {
                return false;
            }

            @Override
            public dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict verdict(net.minecraft.server.level.ServerLevel level, int cx, int cz) {
                return dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.UNSURE; // the pit says nothing
            }
        });
        h.startSequence().thenIdle(2)
                .thenExecute(() -> press(h, t))
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    h.assertValueEqual(t.testRingSeed, dev.restjack.draconicascension.laserdrill.LaserRestore.Verdict.OK, "the ring agrees");
                    h.assertValueEqual(t.testOnlySeed, 1, "from the seed");
                    h.assertValueEqual(t.testOnlyLevel, 0, "not level ground");
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 5, z));
                            h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, z));
                        }
                })
                .thenSucceed();
    }

    /**
     * #589: the ground scan counts a natural block our own ground tag does not list (coal ore, through {@code c:ores}),
     * as it would a modded stone, and still looks past built blocks (planks).
     */
    static void groundUntagged(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int y = 1; y <= 4; y++) h.setBlock(s.inF(3, y, 3), Blocks.COAL_ORE);
        for (int y = 1; y <= 3; y++) h.setBlock(s.inF(6, y, 6), Blocks.OAK_PLANKS);
        BlockPos ore = h.absolutePos(s.inF(3, 4, 3)), planks = h.absolutePos(s.inF(6, 0, 6));
        h.assertValueEqual(QuarryRestore.groundNow(h.getLevel(), ore.getX(), ore.getZ()), ore.getY(), "coal ore is ground");
        h.assertValueEqual(QuarryRestore.groundNow(h.getLevel(), planks.getX(), planks.getZ()), planks.getY(), "planks are not: the floor under them");
        h.succeed();
    }

    /**
     * Item 6, level ground: no saved ground and no seed, so F is filled level with the land round it: grass on top at
     * y 3 like the land round it, dirt under it (the Restore tab's Dirt and stone). A block a player put in the hole stays.
     */
    static void restoreLevel(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = -1; x <= 16; x++)
            for (int z = -1; z <= 16; z++) {
                if (x >= 0 && x < 16 && z >= 0 && z < 16) continue;
                BlockPos p = s.inF(x, 1, z);
                if (Math.abs(p.getX() - s.controller().getX()) <= 1 && Math.abs(p.getZ() - s.controller().getZ()) <= 1) continue;
                h.setBlock(p, Blocks.STONE);
                h.setBlock(s.inF(x, 2, z), Blocks.STONE);
                h.setBlock(s.inF(x, 3, z), Blocks.GRASS_BLOCK);
            }
        BlockPos glass = s.inF(5, 2, 5);
        h.setBlock(glass, Blocks.GLASS);
        QuarryTile t = fillOnly(h, s, QuarryRestore.NO_SEED);
        h.startSequence().thenIdle(2)
                .thenExecute(() -> press(h, t))
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            BlockPos p2 = s.inF(x, 2, z);
                            soil(h, s.inF(x, 1, z));
                            if (!p2.equals(glass)) soil(h, p2);
                            h.assertBlockPresent(Blocks.GRASS_BLOCK, s.inF(x, 3, z));
                            h.assertBlockPresent(Blocks.AIR, s.inF(x, 4, z));
                        }
                    h.assertBlockPresent(Blocks.GLASS, glass);
                    h.assertValueEqual(t.testOnlyLevel, 1, "level ground");
                    h.assertValueEqual(t.testOnlySaved + t.testOnlySeed, 0, "no other source");
                })
                .thenSucceed();
    }

    /**
     * Item 6, the cost: four dirt mined with Restore off, then the Restore button with power for exactly four blocks put back
     * (the Restore cost, 10% of a mined block) plus 5 OP: it puts all four back and leaves 5 OP, so nothing else is paid.
     */
    static void restoreCost(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testSource = QuarryRestore.NO_SEED;
        h.setBlock(chest, Blocks.CHEST);
        QuarryGameTests.laneToF(h, t, s, 1);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore off");
        long mine = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1), place = QuarryRestore.blockCost(mine, 10);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.startSequence().thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "the dig"))
                .thenExecute(() -> {
                    both(h, t, chest);
                    ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, true), "Restore on");
                    t.energy.modifyEnergyStored(4 * place + 5 - t.energy.getOPStored());
                    press(h, t);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.jobOn.get() && t.stateNow() == QuarryMath.State.FINISHED, "the fill: " + t.stateNow()))
                .thenExecute(() -> {
                    h.assertValueEqual(t.restored(), 4L, "all four back");
                    h.assertValueEqual(t.energy.getOPStored(), 5L, "only the Restore cost paid");
                    for (int i = 0; i < 4; i++) soil(h, s.inF(i, 1, 0));
                })
                .thenSucceed();
    }
}
