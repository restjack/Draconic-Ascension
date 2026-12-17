package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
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
                new DAGameTests.Test("quarry_setup_turn_loads_as_box", box, 40, QuarrySetupGameTests::turnLoadsAsBox));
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
        CompoundTag d = t.data(false);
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
        t.load(d, false);
        h.assertValueEqual(t.setup().mode(), QuarryMath.BOX, "the setup is a Box");
        h.assertValueEqual(t.setup().side(), QuarryMath.SIDE_MARKED, "placed by hand");
        h.assertValueEqual(planChunks(t.planOf(t.setup())), want, "the setup covers the same chunks");
        h.assertValueEqual(t.queued().getFirst().mode(), QuarryMath.BOX, "the queued job is a Box");
        h.assertValueEqual(planChunks(t.planOf(t.queued().getFirst())), want, "the queued job covers the same chunks");
        // a running job saved as a Turn lane, three pieces in
        CompoundTag j = t.data(false);
        j.putBoolean("job", true);
        j.putBoolean("running", false);
        j.put("jspec", lane.copy());
        j.putInt("jdir", QuarryMath.EAST);
        j.putInt("jwidth", w);
        j.putInt("jlength", 2);
        j.putBoolean("jturn", true);
        j.putInt("index", 3);
        j.putInt("total", 4 * w);
        t.load(j, false);
        h.assertTrue(t.jobOn.get(), "the job is kept");
        h.assertValueEqual((int) t.jobMode.get(), QuarryMath.BOX, "the job is a Box");
        h.assertTrue(t.lane() == null, "no lane");
        h.assertValueEqual(planChunks(t.plan()), want, "the job covers the same chunks");
        h.assertValueEqual(t.index.get(), 0, "from its first piece");
        h.succeed();
    }
}
