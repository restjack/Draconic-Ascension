package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * The Crystal Quarry's Setup page reworked from the owner's review (#532 onwards): old saves load into the new setup.
 * Numbers for a test go on its own block, never in the shared config.
 */
public final class QuarrySetupGameTests {
    private QuarrySetupGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_setup_turn_loads_as_box", box, 40, QuarrySetupGameTests::turnLoadsAsBox),
                new DAGameTests.Test("quarry_setup_tunnel_marked", box, 40, QuarrySetupGameTests::tunnelMarked),
                new DAGameTests.Test("quarry_setup_tunnel_start_after", box, 300, QuarrySetupGameTests::tunnelStartAfter),
                new DAGameTests.Test("quarry_setup_one_layout", box, 40, QuarrySetupGameTests::oneLayout));
    }

    /** The chunks of an old two-way lane (out {@code width} wide, one width over, back) from the controller's chunk. */
    static Set<String> turnChunks(int ocx, int ocz, int dir, int width, int length) {
        Set<String> out = new HashSet<>();
        int dx = QuarryMath.dx(dir), dz = QuarryMath.dz(dir), rx = -dz, rz = dx, s0 = -(width - 1) / 2;
        for (int a = 1; a <= length; a++)
            for (int side = s0; side < s0 + 2 * width; side++) out.add((ocx + dx * a + rx * side) + "," + (ocz + dz * a + rz * side));
        return out;
    }

    static Set<String> planChunks(QuarryMath.Plan p) {
        Set<String> out = new HashSet<>();
        for (int i = 0; i < p.total(); i++) out.add(p.part(i).cx() + "," + p.part(i).cz());
        return out;
    }

    /**
     * #532: Turn at the end is gone. A save whose setup, queue entry or running job is a Lane with Turn loads as a Box
     * covering the same chunks (placed by hand); the running job goes on from its first piece.
     */
    static void turnLoadsAsBox(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CHAOTIC, true);
        t.testTuning = QuarryMath.Tuning.DEFAULT;
        int w = QuarryMath.width(t.tuning(), t.tier()), ocx = t.getBlockPos().getX() >> 4, ocz = t.getBlockPos().getZ() >> 4;
        Set<String> want = turnChunks(ocx, ocz, QuarryMath.EAST, w, 2);
        CompoundTag d = t.save.data(false);
        CompoundTag lane = QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withLane(QuarryMath.EAST, 2, QuarryMath.FLOOR_BEDROCK));
        lane.putBoolean("turn", true);
        d.put("setup", lane.copy());
        d.putInt("dir", QuarryMath.EAST);
        d.putInt("length", 2);
        d.putBoolean("turn", true);
        CompoundTag q = new CompoundTag();
        ListTag jobs = new ListTag();
        jobs.add(lane.copy());
        q.put("jobs", jobs);
        d.put("queue", q);
        t.save.load(d, false);
        h.assertValueEqual(t.setup().mode(), QuarryMath.BOX, "the setup is a Box");
        h.assertValueEqual(t.setup().side(), QuarryMath.SIDE_MARKED, "placed by hand");
        h.assertValueEqual(planChunks(t.planOf(t.setup())), want, "the setup covers the same chunks");
        h.assertValueEqual(t.queued().getFirst().mode(), QuarryMath.BOX, "the queued job is a Box");
        h.assertValueEqual(planChunks(t.planOf(t.queued().getFirst())), want, "the queued job covers the same chunks");
        // a running job saved as a Turn lane, three pieces in
        CompoundTag j = t.save.data(false);
        j.putBoolean("job", true);
        j.putBoolean("running", false);
        j.put("jspec", lane.copy());
        j.putInt("jdir", QuarryMath.EAST);
        j.putInt("jwidth", w);
        j.putInt("jlength", 2);
        j.putBoolean("jturn", true);
        j.putInt("index", 3);
        j.putInt("total", 4 * w);
        t.save.load(j, false);
        h.assertTrue(t.jobOn.get(), "the job is kept");
        h.assertValueEqual((int) t.jobMode.get(), QuarryMath.BOX, "the job is a Box");
        h.assertTrue(t.lane() == null, "no lane");
        h.assertValueEqual(planChunks(t.plan()), want, "the job covers the same chunks");
        h.assertValueEqual(t.index.get(), 0, "from its first piece");
        h.succeed();
    }

    /**
     * #537: a Tunnel's start marked with the Laser Drill: a start off to the side, the way from the second block's
     * strongest level axis, Y from the start block; out of range and no way are refused; the mark and Start after save
     * and load (old saves: Start after 0).
     */
    static void tunnelMarked(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = QuarryMath.Tuning.DEFAULT;
        ok(h, t.setup(null, t.setup().withMode(QuarryMath.TUNNEL).withTunnel(3, 10, 0, true)), "tunnel");
        BlockPos c = t.getBlockPos(), a = c.offset(4, 3, -6);
        ok(h, t.markTunnel(null, a, a.offset(9, 0, 2)), "marked, going east");
        QuarryMath.Spec m = t.setup();
        h.assertTrue(m.tmark() && m.tx() == 4 && m.tz() == -6 && m.ty() == 3, "the start and its Y");
        h.assertValueEqual(m.dir(), QuarryMath.EAST, "east: the strongest axis");
        int[] b = t.planOf(m).bounds();
        h.assertValueEqual(b[0], c.getX() + 4, "starts at the marked block");
        h.assertValueEqual(b[2], c.getZ() - 7, "centred across it");
        h.assertValueEqual(b[3], c.getX() + 13, "10 long");
        h.assertValueEqual(b[1], c.getY() + 3, "the floor at the start block");
        h.assertValueEqual(t.markTunnel(null, a, a.above()), "tunnel_way", "no way: refused");
        h.assertValueEqual(t.markTunnel(null, c.offset(QuarryMath.BOX_SIDE[QuarryMath.DRAKE] + 1, 0, 0), c), "tunnel_far", "too far: refused");
        h.assertTrue(t.setup().equals(m), "a refusal changes nothing");
        h.assertValueEqual(QuarrySpecs.load(QuarrySpecs.save(m)), m, "the mark saves and loads");
        QuarryMath.Spec after = m.withStart(24, false, 0, 0);
        h.assertValueEqual(QuarrySpecs.load(QuarrySpecs.save(after)), after, "Start after saves and loads");
        h.assertValueEqual(QuarrySpecs.load(new CompoundTag()).after(), 0, "old saves: just past the casings");
        ok(h, t.setup(null, after.withStart(9999, false, 0, 0)), "Start after too far");
        h.assertValueEqual(t.after.get(), QuarryMath.BOX_SIDE[QuarryMath.DRAKE], "kept to the tier's range");
        h.succeed();
    }

    /** #537: Start after 4: the tunnel begins 4 blocks further out; the blocks before it stay; floor and lights still go in. */
    static void tunnelStartAfter(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 3, Blocks.DIRT);
        BlockPos hole = QuarryGameTests.tunnelAt(s, 8, 0, 0);
        h.setBlock(hole, Blocks.AIR);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = QuarryGameTests.fast(4000);
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 16));
        c.setItem(1, new ItemStack(Items.TORCH, 8));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.setup(null, QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(s.dir(), 4, QuarryMath.FLOOR_BEDROCK)
                            .withTunnel(3, 8, 0, true).withStart(4, false, 0, 0)), "tunnel, Start after 4");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 3L * 3 * 8, "3 x 3 x 8");
                    for (int a = 2; a < 6; a++) QuarryFixGameTests.soil(h, QuarryGameTests.tunnelAt(s, a, 0, 1));
                    for (int a = 6; a < 14; a++) {
                        BlockState b = h.getBlockState(QuarryGameTests.tunnelAt(s, a, 0, 1));
                        h.assertTrue(b.isAir(), "open at " + a);
                    }
                    QuarryFixGameTests.soil(h, QuarryGameTests.tunnelAt(s, 14, 0, 1));
                    h.assertTrue(h.getBlockState(hole).isSolid(), "the hole in the floor is filled");
                    h.assertBlockPresent(Blocks.TORCH, QuarryGameTests.tunnelAt(s, 10, -1, 1));
                })
                .thenSucceed();
    }

    /**
     * #538: a Box on a side sits Start after blocks out, centred, and a corner sent from afar is put back on its side
     * (the server works it out); a Tunnel always digs (Drain only goes off when it starts, and needs no Liquid Void);
     * the Setup page's stock line counts plain blocks and torches; Mark with nothing in hand is refused.
     */
    static void oneLayout(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = QuarryMath.Tuning.DEFAULT;
        QuarryMath.Spec box = t.setup().withMode(QuarryMath.BOX).onSide(QuarryMath.NORTH);
        ok(h, t.setup(null, box.withStart(5, false, 0, 0).withBox(QuarryMath.NORTH, 500, box.by(), 500, 10, box.bh(), 12)), "a box 5 out, a far corner sent");
        QuarryMath.Spec b = t.setup();
        h.assertValueEqual(b.bz(), -QuarryMath.GAP - 5 - 12 + 1, "its near side 5 past the casings");
        h.assertValueEqual(b.bx(), -(10 - 1) / 2, "centred across");
        ok(h, t.setup(null, b.withStart(99999, false, 0, 0)), "Start after too far");
        h.assertValueEqual(t.after.get(), QuarryMath.boxSide(t.tuning(), t.tier()), "kept to the tier's range");
        // a Tunnel always digs: Drain only (no Liquid Void here) does not stop it, and the job has it off
        h.assertValueEqual(t.setInfo(null, QuarryTile.INFO_DRAIN, true), "drain_needs_void", "Drain only needs Liquid Void");
        t.drainOnly.set(true);
        ok(h, t.setup(null, t.setup().withMode(QuarryMath.TUNNEL).withLane(s.dir(), 4, QuarryMath.FLOOR_BEDROCK).withTunnel(3, 4, 0, false)
                .withStart(0, false, 0, 0)), "tunnel");
        ok(h, t.start(null), "a Tunnel starts");
        h.assertTrue(t.job() != null && !t.job().drain(), "it digs"); // #540: Drain only is the job's own
        ok(h, t.stop(null), "Stop");
        ok(h, t.clear(null), "Clear");
        // the stock line: plain blocks and torches in the storage
        BlockPos chest = s.backCasing().above();
        h.setBlock(chest, Blocks.CHEST);
        Container c = h.getBlockEntity(chest, ChestBlockEntity.class);
        c.setItem(0, new ItemStack(Items.COBBLESTONE, 20));
        c.setItem(1, new ItemStack(Items.TORCH, 7));
        c.setItem(2, new ItemStack(Items.SAND, 5)); // falls: not a floor block
        long[] st = t.screen.tunnelStock((net.minecraft.server.level.ServerLevel) t.getLevel());
        h.assertValueEqual(st[0], 20L, "20 floor blocks");
        h.assertValueEqual(st[1], 7L, "7 torches");
        h.assertValueEqual(t.markWithDrill(null), "mark.no_drill", "Mark with no drill");
        h.succeed();
    }
}
