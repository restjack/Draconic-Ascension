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
                new DAGameTests.Test("quarry_fix_lake_hole", box, 400, QuarryFixGameTests::lakeHole));
    }

    /**
     * Item 3: a 16 x 16 x 16 box off the chunk grid touches 4 chunks. The Setup estimate, the cap and the job's count
     * agree on 4 (it was "1 of 144" on Setup and "4/4" on the Job page); with a cap of 3 it is refused, saying 4.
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
                    h.assertValueEqual(t.total.get(), 4, "the Job page's count: 4");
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
}
