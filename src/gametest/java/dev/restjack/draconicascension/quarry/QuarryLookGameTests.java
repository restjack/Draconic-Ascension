package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #514: the formed look. The controller sets {@code formed} on its eight casings and the crystal when the multiblock
 * forms or breaks; unformed parts give no light. The crystal's {@code status} follows the quarry (idle, working,
 * waiting, done) and its light follows the status ({@link QuarryCrystalBlock#LIGHT}).
 */
public final class QuarryLookGameTests {
    private QuarryLookGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_look_forms_and_unforms", box, 100, QuarryLookGameTests::formsAndUnforms),
                new DAGameTests.Test("quarry_look_working_and_done", box, 300, QuarryLookGameTests::workingAndDone),
                new DAGameTests.Test("quarry_look_waiting", box, 200, QuarryLookGameTests::waiting));
    }

    /** Every casing round the controller is (or is not) formed, and gives no light either way. */
    static void casings(GameTestHelper h, Site s, boolean formed, String what) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = s.controller().offset(dx, 0, dz);
                BlockState st = h.getBlockState(p);
                if (!st.is(Quarries.CASING.get())) continue;
                h.assertValueEqual(st.getValue(QuarryPartBlock.FORMED), formed, what + ": casing " + dx + "," + dz + " formed");
                h.assertValueEqual(st.getLightEmission(), 0, "a casing gives no block light (its stripes glow in the model)");
            }
    }

    static BlockState crystal(GameTestHelper h, Site s) {
        return h.getBlockState(s.controller().above());
    }

    static void status(GameTestHelper h, Site s, QuarryCrystalBlock.Status want) {
        BlockState c = crystal(h, s);
        h.assertTrue(c.getValue(QuarryPartBlock.FORMED), "the crystal is formed");
        h.assertValueEqual(c.getValue(QuarryCrystalBlock.STATUS), want, "the crystal's status");
        h.assertValueEqual(c.getLightEmission(), QuarryCrystalBlock.LIGHT[want.ordinal()], "the crystal's light for " + want);
    }

    /** No crystal: casings dark. Crystal on: all formed, crystal idle with light. A casing broken: all dark, no light. */
    static void formsAndUnforms(GameTestHelper h) {
        QuarryGameTests.floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, false);
        t.testTuning = fast(1);
        BlockPos corner = s.controller().offset(1, 0, 1);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    casings(h, s, false, "no crystal");
                    BlockState loose = Quarries.CRYSTAL.get().defaultBlockState();
                    h.assertValueEqual(loose.getLightEmission(), 0, "a crystal not part of a quarry gives no light");
                    h.setBlock(s.controller().above(), Quarries.CRYSTAL.get());
                })
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    casings(h, s, true, "formed");
                    status(h, s, QuarryCrystalBlock.Status.IDLE);
                    h.setBlock(corner, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(!t.isFormed(), "a casing broken: not formed"))
                .thenExecute(() -> {
                    casings(h, s, false, "a casing broken");
                    h.assertTrue(!crystal(h, s).getValue(QuarryPartBlock.FORMED), "the crystal is dark");
                    h.assertValueEqual(crystal(h, s).getLightEmission(), 0, "an unformed crystal gives no light");
                    h.setBlock(corner, Quarries.CASING.get());
                })
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed again"))
                .thenExecute(() -> {
                    casings(h, s, true, "formed again (the new casing too)");
                    h.setBlock(s.controller(), Blocks.AIR);
                })
                .thenExecute(() -> {
                    casings(h, s, false, "the controller broken");
                    h.assertTrue(!crystal(h, s).getValue(QuarryPartBlock.FORMED), "the crystal is dark without its controller");
                })
                .thenSucceed();
    }

    /** A slow job: working (light 12). Then fast: it finishes and the crystal shows done (light 10), and stays so. */
    static void workingAndDone(GameTestHelper h) {
        QuarryGameTests.floor(h);
        Site s = site(h);
        for (int i = 0; i < 8; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        t.testTuning = fast(1);
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    status(h, s, QuarryCrystalBlock.Status.IDLE);
                    QuarryGameTests.ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> status(h, s, QuarryCrystalBlock.Status.WORKING))
                .thenExecute(() -> t.testTuning = fast(4000))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "finished"))
                .thenWaitUntil(() -> status(h, s, QuarryCrystalBlock.Status.DONE))
                .thenIdle(QuarryLook.GAP + 5)
                .thenExecute(() -> status(h, s, QuarryCrystalBlock.Status.DONE))
                .thenSucceed();
    }

    /** A Drake quarry with no power: its job waits, the crystal shows waiting (amber, light 9). */
    static void waiting(GameTestHelper h) {
        QuarryGameTests.floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(40);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        laneToF(h, t, s, 1);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> QuarryGameTests.ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power"))
                .thenWaitUntil(() -> status(h, s, QuarryCrystalBlock.Status.WAITING))
                .thenSucceed();
    }
}
